package com.risound.extension.download.local.library;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class LocalFileIdentityTest {
    @Test public void identicalPayloadMatchesEvenWithDifferentReadChunkSizes() throws Exception {
        byte[] data=new byte[70000];
        for(int i=0;i<data.length;i++) data[i]=(byte)i;
        InputStream small=new ByteArrayInputStream(data) {
            @Override public synchronized int read(byte[] b,int off,int len) {
                return super.read(b,off,Math.min(17,len));
            }
        };
        assertTrue(LocalFileIdentity.same(small,new ByteArrayInputStream(data),data.length,()->true));
    }
    @Test public void differentContentWithSameSizeIsNotDuplicate() throws Exception {
        byte[] a=new byte[70000], b=Arrays.copyOf(a,a.length);
        b[b.length-1]=1;
        assertFalse(LocalFileIdentity.same(new ByteArrayInputStream(a),new ByteArrayInputStream(b),a.length,()->true));
    }
    @Test public void shortExtraAndCancelledAreNotDuplicates() throws Exception {
        assertFalse(LocalFileIdentity.same(new ByteArrayInputStream(new byte[1]),new ByteArrayInputStream(new byte[2]),2,()->true));
        assertFalse(LocalFileIdentity.same(new ByteArrayInputStream(new byte[2]),new ByteArrayInputStream(new byte[2]),1,()->true));
        assertFalse(LocalFileIdentity.same(new ByteArrayInputStream(new byte[2]),new ByteArrayInputStream(new byte[2]),2,()->false));
    }
}
