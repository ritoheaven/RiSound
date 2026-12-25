package com.risound.extension.offline.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import java.util.function.Function;

/**
 * Device-confirmed failure: R8 shrinks bytecode names, so the static {@code Maybe.just(Object)} factory
 * that SoundCloud still exposes keeps its shape but not the name {@code just}. {@link InstantFilePlayback}
 * must locate the factory by what it accepts and returns instead of by a literal method name.
 */
public class InstantFilePlaybackTest {

    /** Shape preserved, name replaced by an obfuscated one: static, one Object, same Maybe class back. */
    public static final class RenamedMaybe {
        private RenamedMaybe() {
        }

        public static RenamedMaybe renamedJust(Object item) {
            return new RenamedMaybe();
        }
    }

    /** One Object static factory whose result is a different class than the one queried. */
    public static final class RenamedOther {
        private RenamedOther() {
        }

        public static RenamedMaybe renamedOne(Object item) {
            return new RenamedMaybe();
        }
    }

    /** Static factory with one argument that is not a plain Object. */
    public static final class RenamedStringArg {
        private RenamedStringArg() {
        }

        public static RenamedStringArg renamedString(String value) {
            return new RenamedStringArg();
        }
    }

    /** Static two-argument factory: right class, wrong arity. */
    public static final class RenamedTwo {
        private RenamedTwo() {
        }

        public static RenamedTwo renamedBoth(Object first, Object second) {
            return new RenamedTwo();
        }
    }

    /** Instance factory taking one Object and returning itself: static requirement is what fails it. */
    public static final class RenamedInstance {
        private RenamedInstance() {
        }

        public RenamedInstance renamedOne(Object item) {
            return new RenamedInstance();
        }
    }

    @Test
    public void staticFactoryIsDiscoveredUnderAnObfuscatedName() throws Exception {
        Method found = InstantFilePlayback.justFactory(RenamedMaybe.class);

        assertNotNull(found);
        // No reliance on the old literal name at all; identity is by signature only.
        assertTrue(Modifier.isStatic(found.getModifiers()));
        assertEquals(RenamedMaybe.class, found.getReturnType());
        assertEquals(Object.class, found.getParameterTypes()[0]);
        assertEquals(1, found.getParameterCount());

        Object item = found.invoke(null, "playback item");
        assertNotNull(item);
    }

    @Test
    public void factoryWithNonObjectParameterIsRejected() {
        assertNull(InstantFilePlayback.justFactory(RenamedStringArg.class));
    }

    @Test
    public void wrongArityIsRejected() {
        assertNull(InstantFilePlayback.justFactory(RenamedTwo.class));
    }

    @Test
    public void factoryReturningAnotherClassIsRejected() {
        assertNull(InstantFilePlayback.justFactory(RenamedOther.class));
    }

    @Test
    public void instanceMethodIsRejectedForSignatureLookup() {
        assertNull(InstantFilePlayback.justFactory(RenamedInstance.class));
    }

    /** The supplier functional type the deferred item is built behind: mirrors io.reactivex.rxjava3.functions.Supplier. */
    public interface SupplierStub {
        Object get();
    }

    /** Sibling of the supplier functional type: its methods must stay plain proxy methods. */
    public interface SiblingFunctional {
        Object apply(Object item);
    }

    /** Functional argument the deferred factory takes: its no-arg get() is what starts item construction. */
    public interface DeferItemSupplier {
        Object get();
    }

    /** Stand-in for the deferred factory of io.reactivex.rxjava3.core.Maybe under an obfuscated name: static, takes the functional supplier (no-arg get()), returns the wrapper class itself. */
    public static final class RenamedDeferredFactory {
        private RenamedDeferredFactory() {
        }

        public static RenamedDeferredFactory renamedDefer(DeferItemSupplier deferredSource) {
            return new RenamedDeferredFactory();
        }
    }

    @Test
    public void deferredFactoryIsDiscoveredByShape() throws Exception {
        Method found = InstantFilePlayback.deferredFactory(RenamedDeferredFactory.class);

        assertNotNull(found);
        assertTrue(Modifier.isStatic(found.getModifiers()));
        assertEquals(RenamedDeferredFactory.class, found.getReturnType());
        assertEquals(DeferItemSupplier.class, found.getParameterTypes()[0]);
        assertEquals(1, found.getParameterCount());

        Object wrapper = found.invoke(null, (DeferItemSupplier) () -> null);
        assertNotNull(wrapper);
    }

    @Test
    public void deferredFactoryWithNonFunctionalArgumentIsRejected() {
        assertNull(InstantFilePlayback.deferredFactory(RenamedStringArg.class));
    }

    @Test
    public void deferredFactoryReturningAnotherClassIsRejected() {
        assertNull(InstantFilePlayback.deferredFactory(RenamedOther.class));
    }

    @Test
    public void instanceFactoryIsNotTheDeferredFactory() {
        assertNull(InstantFilePlayback.deferredFactory(RenamedInstance.class));
    }

    @Test
    public void siblingFunctionalInterfaceIsNotAFunctionalArgument() {
        assertFalse(InstantFilePlayback.deferredArgumentIsFunctional(SiblingFunctional.class));
        assertTrue(InstantFilePlayback.deferredArgumentIsFunctional(DeferItemSupplier.class));
    }

    @Test
    public void nullInputGracefullyReturnsOriginal() {
        // A null maybe short-circuits: the deferred chain is never built and the original comes back.
        assertNull(InstantFilePlayback.deferredPlaybackItem(null, null, 0L, null));
    }

    @Test
    public void supplierGetOfDiscoveredProxyDefersItemUntilGet() {
        // The deferred wrapper is built on the argument type of the discovered factory: its functional get()
        // is the only entry point where item construction may start, and the null source is untouched.
        Method factory = InstantFilePlayback.deferredFactory(RenamedDeferredFactory.class);
        assertNotNull(factory);
        Object maybe = new Object();
        DeferItemSupplier supplier = (DeferItemSupplier) InstantFilePlayback.supplierProxy(
                RenamedDeferredFactory.class.getClassLoader(),
                factory.getParameterTypes()[0], maybe, null, 0L, null);

        assertSame(maybe, supplier.get());
    }

    @Test
    public void supplierGetDispatchesItemConstructionOnResolvedSource() {
        // No mutable global is installed: a functional source callback answers with a known sentinel, and
        // supplierProxy dispatches supplier.get() exactly through that answer.
        Object itemUrns = new RenamedDeferredFactory();
        Function<Object, Object> sentinelItemFactory = urn -> "sentinel-playable-item";
        Object maybe = new Object();
        Method factory = InstantFilePlayback.deferredFactory(RenamedDeferredFactory.class);
        DeferItemSupplier supplier = (DeferItemSupplier) InstantFilePlayback.supplierProxy(
                RenamedDeferredFactory.class.getClassLoader(),
                factory.getParameterTypes()[0], maybe, null, 0L, itemUrns, sentinelItemFactory);

        // The exact dispatched answer of the supplier get(), not a proxy method and not the machinery passthrough.
        assertEquals("sentinel-playable-item", supplier.get());
    }

    @Test
    public void siblingFunctionalMethodIsNotAMethodToPlay() throws Exception {
        Method apply = SiblingFunctional.class.getMethod("apply", Object.class);
        Method supplierGet = SupplierStub.class.getMethod("get");

        // Only a method declared on the queried supplier type is treated as a supplier method.
        assertFalse(InstantFilePlayback.isSupplierGet(SupplierStub.class, apply));
        assertTrue(InstantFilePlayback.isSupplierGet(SupplierStub.class, supplierGet));
    }
}
