package app.risound.shaded.compat;

import java.io.UnsupportedEncodingException;
import java.math.BigInteger;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * Stand-ins for Java methods that NewPipeExtractor and its libraries call, but that Android has only since a later
 * version than Arsound runs on: such a call fails there with NoSuchMethodError. The build rewrites every call to them
 * in the packed library into a call to the method of the same name here (see build.gradle.kts).
 */
@SuppressWarnings("unused")
public final class JavaCompat {
    private JavaCompat() {
    }

    /** {@code Collectors.toUnmodifiableList()}, Android 13. */
    public static <T> Collector<T, ?, List<T>> toUnmodifiableList() {
        return Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList);
    }

    /** {@code URLEncoder.encode(String, Charset)}, Android 13. */
    public static String encode(String value, Charset charset) {
        try {
            return URLEncoder.encode(value, charset.name());
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /** {@code URLDecoder.decode(String, Charset)}, Android 13. */
    public static String decode(String value, Charset charset) {
        try {
            return URLDecoder.decode(value, charset.name());
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /** {@code BigInteger.intValueExact()}, Android 12. */
    public static int intValueExact(BigInteger value) {
        if (value.bitLength() > 31) throw new ArithmeticException("BigInteger out of int range");
        return value.intValue();
    }

    /** {@code String.isBlank()}, Android 13: empty, or only Unicode whitespace. */
    public static boolean isBlank(String value) {
        int length = value.length();
        int index = 0;
        while (index < length) {
            int codePoint = value.codePointAt(index);
            if (!Character.isWhitespace(codePoint)) return false;
            index += Character.charCount(codePoint);
        }
        return true;
    }

    /** {@code Optional.or(Supplier)}, Android 13. */
    public static <T> Optional<T> or(Optional<T> optional, Supplier<? extends Optional<? extends T>> supplier) {
        Objects.requireNonNull(supplier);
        if (optional.isPresent()) return optional;
        @SuppressWarnings("unchecked")
        Optional<T> result = (Optional<T>) supplier.get();
        return Objects.requireNonNull(result);
    }

    /** {@code Math.multiplyHigh(long, long)}, Android 12: the high 64 bits of the signed 128-bit product. */
    public static long multiplyHigh(long x, long y) {
        // The 32-bit halves of both factors, multiplied out as in Hacker's Delight, Section 8-2.
        long x1 = x >> 32;
        long x2 = x & 0xFFFFFFFFL;
        long y1 = y >> 32;
        long y2 = y & 0xFFFFFFFFL;
        long middle = x1 * y2 + ((x2 * y2) >>> 32);
        long high = x1 * y1 + (middle >> 32);
        middle = (middle & 0xFFFFFFFFL) + x2 * y1;
        return high + (middle >> 32);
    }
}
