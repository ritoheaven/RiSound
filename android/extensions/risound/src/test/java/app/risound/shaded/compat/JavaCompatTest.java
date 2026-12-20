package app.risound.shaded.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import org.junit.Test;

/**
 * JavaCompat replaces Java methods missing on older Android, so it has to behave exactly like them. The reflection
 * checks pin the erased signatures that the build rewrites calls to.
 */
public class JavaCompatTest {
    @Test
    public void theErasedSignaturesMatchTheRewrittenCalls() throws Exception {
        Method isBlank = JavaCompat.class.getMethod("isBlank", String.class);
        assertEquals(boolean.class, isBlank.getReturnType());
        Method or = JavaCompat.class.getMethod("or", Optional.class, Supplier.class);
        assertEquals(Optional.class, or.getReturnType());
        Method multiplyHigh = JavaCompat.class.getMethod("multiplyHigh", long.class, long.class);
        assertEquals(long.class, multiplyHigh.getReturnType());
    }

    @Test
    public void anEmptyTextIsBlank() {
        assertTrue(JavaCompat.isBlank(""));
    }

    @Test
    public void asciiWhitespaceIsBlank() {
        assertTrue(JavaCompat.isBlank(" \t\n\r\u000B\f"));
    }

    @Test
    public void unicodeWhitespaceIsBlank() {
        assertTrue(JavaCompat.isBlank("\u2003\u2028\u3000"));
    }

    @Test
    public void spacesThatCharacterDoesNotCallWhitespaceAreNotBlank() {
        assertFalse(JavaCompat.isBlank("\u00A0"));
        assertFalse(JavaCompat.isBlank("\u2007"));
        assertFalse(JavaCompat.isBlank("\u202F"));
    }

    @Test
    public void aTextWithANonWhitespaceCodePointIsNotBlank() {
        assertFalse(JavaCompat.isBlank("a"));
        assertFalse(JavaCompat.isBlank(" \u2003a "));
        assertFalse(JavaCompat.isBlank("\uD83D\uDE00"));
        assertFalse(JavaCompat.isBlank("\u2003\uD83D\uDE00"));
    }

    @Test
    public void aPresentOptionalIsReturnedAsItIsWithoutAskingTheSupplier() {
        Optional<String> present = Optional.of("a");
        AtomicBoolean asked = new AtomicBoolean();
        Optional<String> result = JavaCompat.or(present, () -> {
            asked.set(true);
            return Optional.of("b");
        });
        assertSame(present, result);
        assertFalse(asked.get());
    }

    @Test
    public void anEmptyOptionalGivesTheSupplierResult() {
        Optional<String> fallback = Optional.of("b");
        assertSame(fallback, JavaCompat.or(Optional.empty(), () -> fallback));
        assertSame(Optional.empty(), JavaCompat.or(Optional.empty(), Optional::empty));
    }

    @Test
    public void aNullSupplierIsRefusedEvenWhenPresent() {
        try {
            JavaCompat.or(Optional.of("a"), null);
            fail();
        } catch (NullPointerException expected) {
            // As Optional.or does.
        }
    }

    @Test
    public void aSupplierThatReturnsNullIsRefused() {
        try {
            JavaCompat.or(Optional.<String>empty(), () -> null);
            fail();
        } catch (NullPointerException expected) {
            // As Optional.or does.
        }
    }

    @Test
    public void multiplyHighGivesTheHighWordOfTheSignedProduct() {
        assertEquals(0L, JavaCompat.multiplyHigh(0L, 0L));
        assertEquals(0L, JavaCompat.multiplyHigh(1L, 0L));
        assertEquals(0L, JavaCompat.multiplyHigh(-1L, -1L));
        assertEquals(-1L, JavaCompat.multiplyHigh(1L, -1L));
        assertEquals(-1L, JavaCompat.multiplyHigh(-1L, Long.MAX_VALUE));
        assertEquals(-1L, JavaCompat.multiplyHigh(Long.MIN_VALUE, 1L));
        assertEquals(0L, JavaCompat.multiplyHigh(Long.MIN_VALUE, -1L));
        assertEquals(1L << 62, JavaCompat.multiplyHigh(Long.MIN_VALUE, Long.MIN_VALUE));
        assertEquals((1L << 62) - 1, JavaCompat.multiplyHigh(Long.MAX_VALUE, Long.MAX_VALUE));
        assertEquals(1L, JavaCompat.multiplyHigh(1L << 32, 1L << 32));
        assertEquals(0L, JavaCompat.multiplyHigh(0xFFFFFFFFL, 0xFFFFFFFFL));
        assertEquals(-1L, JavaCompat.multiplyHigh(-1L, 0xFFFFFFFFL));
    }

    @Test
    public void multiplyHighAgreesWithTheJdkMethod() {
        long[] values = {
            0L, 1L, -1L, 2L, -2L, 3L,
            Integer.MAX_VALUE, Integer.MIN_VALUE,
            0x80000000L, 0xFFFFFFFFL, 0x100000000L,
            0x7FFFFFFF00000000L, 0xFFFFFFFF00000000L,
            Long.MAX_VALUE - 1, Long.MAX_VALUE,
            Long.MIN_VALUE + 1, Long.MIN_VALUE,
            1234567890123456789L, -1234567890123456789L,
        };
        for (long x : values) {
            for (long y : values) {
                assertEquals("x=" + x + ", y=" + y, Math.multiplyHigh(x, y), JavaCompat.multiplyHigh(x, y));
            }
        }
        Random random = new Random(42);
        for (int index = 0; index < 10000; index++) {
            long x = random.nextLong();
            long y = random.nextLong();
            assertEquals("x=" + x + ", y=" + y, Math.multiplyHigh(x, y), JavaCompat.multiplyHigh(x, y));
        }
    }
}
