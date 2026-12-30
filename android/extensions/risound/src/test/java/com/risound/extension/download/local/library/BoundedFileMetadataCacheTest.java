package com.risound.extension.download.local.library;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class BoundedFileMetadataCacheTest {
    @Test public void bulkScanRetainsWarmEntriesAndReturnsWholeLibrary() throws Exception {
        Path dir = Files.createTempDirectory("metadata-cache");
        try {
            BoundedFileMetadataCache<String> cache = new BoundedFileMetadataCache<>(8, s -> true);
            AtomicInteger reads = new AtomicInteger();
            java.util.function.Function<File, String> read = f -> {
                reads.incrementAndGet();
                return f.getName();
            };
            for (int i=0; i<128; i++) Files.write(dir.resolve("track"+i), new byte[]{1});
            for (int i=0; i<128; i++) assertEquals("track"+i, cache.get(dir.resolve("track"+i).toFile(), false, read));
            assertEquals(8, cache.size());
            assertEquals(128, reads.get());
            for (int i=0; i<128; i++) assertEquals("track"+i, cache.get(dir.resolve("track"+i).toFile(), false, read));
            assertEquals(248, reads.get());
            assertEquals(8, cache.size());
            cache.get(dir.resolve("track127").toFile(), true, read);
            assertEquals(8, cache.size());
            int count=reads.get();
            assertEquals("track127", cache.get(dir.resolve("track127").toFile(), true, read));
            assertEquals(count, reads.get());
        } finally {
            try (java.util.stream.Stream<Path> files = Files.list(dir)) {
                for (Path p : (Iterable<Path>)files::iterator) Files.delete(p);
            }
            Files.delete(dir);
        }
    }

    @Test public void changedFileAndExplicitForgetInvalidateOnlyThatPath() throws Exception {
        Path dir=Files.createTempDirectory("metadata-change");
        File a=Files.write(dir.resolve("a"), new byte[]{1}).toFile();
        File b=Files.write(dir.resolve("a|suffix"), new byte[]{1}).toFile();
        try {
            BoundedFileMetadataCache<Integer> cache=new BoundedFileMetadataCache<>(4, v -> true);
            AtomicInteger reads=new AtomicInteger();
            java.util.function.Function<File,Integer> read=f->reads.incrementAndGet();
            assertEquals(Integer.valueOf(1),cache.get(a,true,read));
            assertEquals(Integer.valueOf(2),cache.get(b,true,read));
            Files.write(a.toPath(),new byte[]{1,2});
            assertEquals(Integer.valueOf(3),cache.get(a,true,read));
            cache.forget(a);
            assertEquals(Integer.valueOf(4),cache.get(a,true,read));
            assertEquals(Integer.valueOf(2),cache.get(b,true,read));
            assertEquals(2,cache.size());
        } finally {
            Files.delete(a.toPath()); Files.delete(b.toPath()); Files.delete(dir);
        }
    }

    @Test public void changedDuringReadIsNotPublished() throws Exception {
        Path path=Files.createTempFile("metadata-read",".test");
        File f=path.toFile();
        try {
            BoundedFileMetadataCache<String> cache=new BoundedFileMetadataCache<>(4,v->true);
            assertEquals("old",cache.get(f,true,file->{
                try { Files.write(path,new byte[]{1,2,3}); } catch (Exception e) { throw new AssertionError(e); }
                return "old";
            }));
            assertEquals(0,cache.size());
            assertEquals("new",cache.get(f,true,file->"new"));
            assertEquals(1,cache.size());
        } finally { Files.delete(path); }
    }

    @Test public void invalidationDuringReadDoesNotRepopulate() throws Exception {
        Path path=Files.createTempFile("metadata-forget",".test");
        try {
            BoundedFileMetadataCache<String> cache=new BoundedFileMetadataCache<>(4,v->true);
            assertEquals("old",cache.get(path.toFile(),true,file->{cache.forget(file);return "old";}));
            assertEquals(0,cache.size());
            assertEquals("new",cache.get(path.toFile(),true,file->"new"));
        } finally { Files.delete(path); }
    }

    @Test public void tenThousandTrackScanIsCompleteAndCacheRemainsBounded() throws Exception {
        Path dir=Files.createTempDirectory("metadata-large-library");
        try {
            BoundedFileMetadataCache<String> cache=new BoundedFileMetadataCache<>(2048, v->true);
            AtomicInteger reads=new AtomicInteger();
            java.util.function.Function<File,String> read=file->{reads.incrementAndGet();return file.getName();};
            for(int i=0;i<10000;i++) Files.write(dir.resolve("track"+i), new byte[]{1});
            for(int i=0;i<10000;i++) assertEquals("track"+i,cache.get(dir.resolve("track"+i).toFile(),false,read));
            assertEquals(2048,cache.size());
            for(int i=0;i<10000;i++) assertEquals("track"+i,cache.get(dir.resolve("track"+i).toFile(),false,read));
            assertEquals(17952,reads.get());
            assertEquals(2048,cache.size());
        } finally {
            try (java.util.stream.Stream<Path> files = Files.list(dir)) {
                for (Path p : (Iterable<Path>)files::iterator) Files.delete(p);
            }
            Files.delete(dir);
        }
    }

    @Test public void oversizedMetadataIsReturnedButNotRetained() throws Exception {
        Path path=Files.createTempFile("metadata-large",".test");
        try {
            BoundedFileMetadataCache<String> cache=new BoundedFileMetadataCache<>(4,v->v.length()<=3);
            assertEquals("oversized",cache.get(path.toFile(),true,file->"oversized"));
            assertEquals(0,cache.size());
            assertEquals("ok",cache.get(path.toFile(),true,file->"ok"));
            assertEquals(1,cache.size());
        } finally { Files.delete(path); }
    }
}
