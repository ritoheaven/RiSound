package com.risound.extension.download.local.library;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.BooleanSupplier;

/** Exact streaming comparison of two user-local files with the same declared size. */
final class LocalFileIdentity {
    private LocalFileIdentity() {}
    static boolean same(InputStream left, InputStream right, long size, BooleanSupplier current) throws IOException {
        if (size < 0) return false;
        DataInputStream a = new DataInputStream(left), b = new DataInputStream(right);
        byte[] x = new byte[32 * 1024], y = new byte[x.length];
        long remaining = size;
        try {
            while (remaining > 0) {
                if (!current.getAsBoolean()) return false;
                int count = (int) Math.min(x.length, remaining);
                a.readFully(x, 0, count);
                if (!current.getAsBoolean()) return false;
                b.readFully(y, 0, count);
                for (int i = 0; i < count; i++) if (x[i] != y[i]) return false;
                remaining -= count;
            }
            return current.getAsBoolean() && a.read() == -1 && current.getAsBoolean() && b.read() == -1;
        } catch (EOFException shorter) {
            return false;
        }
    }
}
