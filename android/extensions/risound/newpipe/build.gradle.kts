import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

// NewPipeExtractor with every dependency moved into its own package.
// SoundCloud already ships com.google.protobuf, so an unmoved copy would clash with it.
plugins {
    kotlin("jvm")
    alias(libs.plugins.shadow)
}

repositories {
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}

val shade: Configuration by configurations.creating {
    configurations.getByName("compileClasspath").extendsFrom(this)
    configurations.getByName("runtimeClasspath").extendsFrom(this)
}

dependencies {
    shade(libs.newpipe.extractor)
}

val shadowJar = tasks.named<ShadowJar>("shadowJar") {
    configurations = listOf(shade)
    val prefix = "app.risound.shaded"
    relocate("org.schabi.newpipe", "$prefix.newpipe")
    relocate("com.grack.nanojson", "$prefix.nanojson")
    relocate("org.jsoup", "$prefix.jsoup")
    relocate("org.mozilla", "$prefix.mozilla")
    relocate("com.google.protobuf", "$prefix.protobuf")
    relocate("javax.annotation", "$prefix.javax.annotation")
    exclude("META-INF/**", "**/*.proto", "core/**")
    doLast { replaceNewerJavaCalls(archiveFile.get().asFile) }
}

/**
 * Calls to Java methods that Android has only since a later version than Arsound runs on (owner, name, descriptor),
 * rewritten into calls to app.risound.shaded.compat.JavaCompat. Instance methods there take the object first.
 */
val newerJavaCalls = mapOf(
    Triple("java/util/stream/Collectors", "toUnmodifiableList", "()Ljava/util/stream/Collector;") to
        "()Ljava/util/stream/Collector;",
    Triple("java/net/URLEncoder", "encode", "(Ljava/lang/String;Ljava/nio/charset/Charset;)Ljava/lang/String;") to
        "(Ljava/lang/String;Ljava/nio/charset/Charset;)Ljava/lang/String;",
    Triple("java/net/URLDecoder", "decode", "(Ljava/lang/String;Ljava/nio/charset/Charset;)Ljava/lang/String;") to
        "(Ljava/lang/String;Ljava/nio/charset/Charset;)Ljava/lang/String;",
    Triple("java/math/BigInteger", "intValueExact", "()I") to "(Ljava/math/BigInteger;)I",
    Triple("java/lang/String", "isBlank", "()Z") to "(Ljava/lang/String;)Z",
    Triple("java/util/Optional", "or", "(Ljava/util/function/Supplier;)Ljava/util/Optional;") to
        "(Ljava/util/Optional;Ljava/util/function/Supplier;)Ljava/util/Optional;",
    Triple("java/lang/Math", "multiplyHigh", "(JJ)J") to "(JJ)J",
)

fun replaceNewerJavaCalls(jar: File) {
    val compat = "app/risound/shaded/compat/JavaCompat"
    val rewritten = File(jar.path + ".tmp")
    // A fixed timestamp and entries sorted by name keep the rewritten JAR byte-for-byte reproducible.
    val entryTime = LocalDateTime.of(1980, 2, 1, 0, 0)
    val applied = mutableSetOf<Triple<String, String, String>>()
    var count = 0
    try {
        ZipFile(jar).use { input ->
            // Every mapping must have its static shim, or the rewrite would call a method that does not exist.
            val shims = mutableMapOf<Pair<String, String>, Boolean>()
            val compatClass = input.getEntry("$compat.class")
                ?: throw GradleException("${jar.name} has no $compat class to rewrite calls to")
            ClassReader(input.getInputStream(compatClass).use { it.readBytes() }).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        shims[name!! to descriptor!!] = (access and Opcodes.ACC_STATIC) != 0
                        return null
                    }
                },
                ClassReader.SKIP_CODE,
            )
            val missingShims = newerJavaCalls.filter { (call, replacement) -> shims[call.second to replacement] != true }
            if (missingShims.isNotEmpty()) {
                throw GradleException(
                    "JavaCompat has no static shim for " + missingShims.keys.joinToString { "${it.first}.${it.second}${it.third}" },
                )
            }
            ZipOutputStream(rewritten.outputStream().buffered()).use { output ->
                for (entry in input.entries().toList().sortedBy { it.name }) {
                    var bytes = input.getInputStream(entry).use { it.readBytes() }
                    if (entry.name.endsWith(".class")) {
                        val reader = ClassReader(bytes)
                        val writer = ClassWriter(reader, 0)
                        val isCompat = entry.name.startsWith(compat)
                        var changed = false
                        reader.accept(object : ClassVisitor(Opcodes.ASM9, writer) {
                            override fun visitMethod(
                                access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?,
                            ): MethodVisitor = object : MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                                override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
                                    val call = Triple(owner, name, descriptor)
                                    val replacement = newerJavaCalls[call]
                                    if (replacement == null) {
                                        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
                                    } else if (isCompat) {
                                        // JavaCompat is never rewritten, so it must not rely on the methods it stands in for.
                                        throw GradleException("$compat.$name$descriptor must not call $owner.$name itself")
                                    } else {
                                        changed = true
                                        count++
                                        applied += call
                                        super.visitMethodInsn(Opcodes.INVOKESTATIC, compat, name, replacement, false)
                                    }
                                }
                            }
                        }, 0)
                        if (changed) bytes = writer.toByteArray()
                    }
                    output.putNextEntry(ZipEntry(entry.name).apply {
                        setTimeLocal(entryTime)
                        comment = entry.comment
                    })
                    output.write(bytes)
                    output.closeEntry()
                }
            }
        }
        replaceAtomically(rewritten, jar)
    } catch (failure: Throwable) {
        try {
            Files.deleteIfExists(rewritten.toPath())
        } catch (ignored: IOException) {
            // The rewrite failure is the one to report.
        }
        throw failure
    }
    val unused = newerJavaCalls.keys - applied
    if (unused.isNotEmpty()) {
        logger.warn("No call was rewritten for $unused; these mappings may be obsolete")
    }
    logger.lifecycle("Rewrote $count calls to Java methods newer than Android 12 in ${jar.name}")
}

/** Replaces [target] with [source] atomically where supported, and fails the task when it cannot. */
fun replaceAtomically(source: File, target: File) {
    try {
        Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } catch (atomicFailure: IOException) {
        // ATOMIC_MOVE ignores REPLACE_EXISTING, so replacing an existing file is implementation specific and may
        // fail even where a plain move works. A failing plain move still fails the task.
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: IOException) {
            failure.addSuppressed(atomicFailure)
            throw failure
        }
    }
}

/**
 * Checks [replaceAtomically] in the build itself, so the JAR swap needs no separate build-logic module: run
 * ./gradlew :extensions:risound:newpipe:testReplaceAtomically (check runs it too).
 */
val testReplaceAtomically = tasks.register("testReplaceAtomically") {
    group = "verification"
    description = "Checks that the rewritten JAR replaces the old one and that a failed move fails the task."
    doLast {
        fun file(name: String, text: String): File = temporaryDir.resolve(name).apply {
            parentFile.mkdirs()
            writeText(text)
        }

        // A successful replacement: the new JAR is in place and the source is gone.
        val source = file("source.jar", "new")
        val target = file("target.jar", "old")
        replaceAtomically(source, target)
        check(target.readText() == "new") { "the target was not replaced: ${target.readText()}" }
        check(!source.exists()) { "the source still exists after the move" }

        // A failed replacement: it must fail the task instead of leaving the stale JAR as if the rewrite succeeded.
        val blockedSource = file("blocked-source.jar", "new")
        val blockedTarget = temporaryDir.resolve("blocked-target").apply { mkdirs() }
        file("blocked-target/keep.txt", "keep")
        val failure = try {
            replaceAtomically(blockedSource, blockedTarget)
            null
        } catch (expected: IOException) {
            expected
        }
        val failed = checkNotNull(failure) { "a failed move was swallowed" }
        check(failed.suppressed.isNotEmpty()) { "the plain move was not tried after the atomic move failed" }
        check(blockedSource.readText() == "new") { "the source was lost by the failed move" }
        check(File(blockedTarget, "keep.txt").readText() == "keep") { "the target changed by the failed move" }
    }
}

tasks.named("check") { dependsOn(testReplaceAtomically) }

configurations.named("runtimeElements") {
    isCanBeConsumed = true
    isCanBeResolved = false

    outgoing.artifacts.clear()
    outgoing.artifact(shadowJar)
}!!.let { artifacts { add(it.name, shadowJar) } }
