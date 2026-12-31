package com.dopinder.g10ir;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Encodes common IR protocols into the Google G10/G20 BLE IR GATT payload format:
 *   byte[0]    = 0x03 (mode: once + repeat burst pairs)
 *   byte[1]    = 0x21 (33% duty cycle)
 *   byte[2..3] = carrier frequency in 100 Hz units (big-endian)
 *   byte[4..5] = once burst-pair count (big-endian)
 *   byte[6..7] = repeat burst-pair count (big-endian)
 *   payload    = (once + repeat) pairs of (mark_cycles, space_cycles), big-endian uint16
 */
public final class IrEncoder {

    private IrEncoder() {}

    /**
     * Unified dispatcher for probonopd/irdb protocol names.
     * Returns null if the protocol is not supported.
     */
    public static byte[] encode(String protocol, int device, int subdevice, int function) {
        if (protocol == null) return null;
        String p = protocol.trim().toLowerCase(Locale.US);
        switch (p) {
            case "nec":
            case "nec1":
            case "nec2":
            case "nec-y1":
            case "nec-y2":
            case "nec-y3":
                if (subdevice >= 0) {
                    return necExt(((subdevice & 0xFF) << 8) | (device & 0xFF), function);
                }
                return nec(device, function);

            case "necx1":
            case "necx2":
            case "samsung32":
            case "samsung":
                if (subdevice >= 0) {
                    return samsung32Ext(device, subdevice, function);
                }
                return samsung32(device, function);

            case "sony12":
                return sony(12, device, 0, function);
            case "sony15":
                return sony(15, device, 0, function);
            case "sony20":
                return sony(20, device, Math.max(0, subdevice), function);

            case "rc5":
            case "rc5x":
                return rc5(device, function);

            case "rc6":
            case "rc6-0":
                return rc6(device, function);

            case "panasonic":
            case "kaseikyo":
                return panasonic(device, Math.max(0, subdevice), function);

            case "sharp":
            case "denon":
                return sharp(device, function);

            case "jvc":
                return jvc(device, function);

            case "rca":
            case "rca-38":
                return rca(device, function, p.equals("rca-38") ? 38000 : 56000);

            case "apple":
                return necExt(0x87EE, function);

            default:
                return null;
        }
    }

    public static byte[] packG10(int freqHz, List<Integer> oncePairs, List<Integer> repeatPairs) {
        int freq100 = Math.round(freqHz / 100.0f);
        int onceCount = oncePairs.size() / 2;
        int repCount = repeatPairs.size() / 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x03);
        out.write(0x21);
        out.write((freq100 >> 8) & 0xFF);
        out.write(freq100 & 0xFF);
        out.write((onceCount >> 8) & 0xFF);
        out.write(onceCount & 0xFF);
        out.write((repCount >> 8) & 0xFF);
        out.write(repCount & 0xFF);
        for (int v : oncePairs) {
            out.write((v >> 8) & 0xFF);
            out.write(v & 0xFF);
        }
        for (int v : repeatPairs) {
            out.write((v >> 8) & 0xFF);
            out.write(v & 0xFF);
        }
        return out.toByteArray();
    }

    private static int usToCycles(double us, int freqHz) {
        return Math.max(1, (int) Math.round(us * freqHz / 1_000_000.0));
    }

    public static byte[] nec(int addr8, int cmd8) {
        int addrLo = addr8 & 0xFF;
        int addrHi = (~addrLo) & 0xFF;
        return necExt((addrHi << 8) | addrLo, cmd8);
    }

    public static byte[] necExt(int addr16, int cmd8) {
        final int freq = 38000;
        int b0 = addr16 & 0xFF;
        int b1 = (addr16 >> 8) & 0xFF;
        int b2 = cmd8 & 0xFF;
        int b3 = (~b2) & 0xFF;
        int[] bytes = new int[]{b0, b1, b2, b3};

        List<Integer> once = new ArrayList<>();
        int total = 0;
        int hdrM = usToCycles(9000, freq);
        int hdrS = usToCycles(4500, freq);
        int bitM = usToCycles(562.5, freq);
        int zeroS = usToCycles(562.5, freq);
        int oneS = usToCycles(1687.5, freq);

        once.add(hdrM); once.add(hdrS);
        total += hdrM + hdrS;
        for (int b : bytes) {
            for (int bit = 0; bit < 8; bit++) {
                int s = ((b >> bit) & 1) != 0 ? oneS : zeroS;
                once.add(bitM); once.add(s);
                total += bitM + s;
            }
        }
        int frameCycles = usToCycles(108000, freq);
        once.add(bitM);
        once.add(Math.max(usToCycles(20000, freq), frameCycles - total - bitM));

        List<Integer> rep = new ArrayList<>();
        int repS = usToCycles(2250, freq);
        rep.add(hdrM); rep.add(repS);
        rep.add(bitM); rep.add(frameCycles - hdrM - repS - bitM);
        return packG10(freq, once, rep);
    }

    public static byte[] samsung32(int addr8, int cmd8) {
        return samsung32Ext(addr8, addr8, cmd8);
    }

    public static byte[] samsung32Ext(int dev, int sub, int cmd8) {
        final int freq = 38000;
        int c = cmd8 & 0xFF;
        int[] bytes = new int[]{dev & 0xFF, sub & 0xFF, c, (~c) & 0xFF};

        List<Integer> frame = new ArrayList<>();
        int total = 0;
        int hdrM = usToCycles(4500, freq);
        int hdrS = usToCycles(4500, freq);
        int bitM = usToCycles(560, freq);
        int zeroS = usToCycles(560, freq);
        int oneS = usToCycles(1690, freq);

        frame.add(hdrM); frame.add(hdrS);
        total += hdrM + hdrS;
        for (int b : bytes) {
            for (int bit = 0; bit < 8; bit++) {
                int s = ((b >> bit) & 1) != 0 ? oneS : zeroS;
                frame.add(bitM); frame.add(s);
                total += bitM + s;
            }
        }
        int frameCycles = usToCycles(108000, freq);
        frame.add(bitM);
        frame.add(Math.max(usToCycles(20000, freq), frameCycles - total - bitM));
        return packG10(freq, frame, frame);
    }

    public static byte[] sony12(int addr5, int cmd7) {
        return sony(12, addr5, 0, cmd7);
    }

    public static byte[] sony(int bits, int dev, int sub, int cmd7) {
        final int freq = 40000;
        int data;
        if (bits == 12) {
            data = ((dev & 0x1F) << 7) | (cmd7 & 0x7F);
        } else if (bits == 15) {
            data = ((dev & 0xFF) << 7) | (cmd7 & 0x7F);
        } else {
            bits = 20;
            data = ((sub & 0xFF) << 12) | ((dev & 0x1F) << 7) | (cmd7 & 0x7F);
        }

        List<Integer> frame = new ArrayList<>();
        int total = 0;
        int hdrM = usToCycles(2400, freq);
        int gapS = usToCycles(600, freq);
        int zeroM = usToCycles(600, freq);
        int oneM = usToCycles(1200, freq);

        frame.add(hdrM); frame.add(gapS);
        total += hdrM + gapS;
        for (int i = 0; i < bits; i++) {
            int m = ((data >> i) & 1) != 0 ? oneM : zeroM;
            frame.add(m);
            if (i < bits - 1) {
                frame.add(gapS);
                total += m + gapS;
            } else {
                int frameCycles = usToCycles(45000, freq);
                frame.add(Math.max(usToCycles(15000, freq), frameCycles - total - m));
            }
        }
        return packG10(freq, frame, frame);
    }

    public static byte[] rc6(int addr8, int cmd8) {
        List<Integer> seq = new ArrayList<>();
        seq.add(96);
        int totalCycles = 96;
        boolean curMark = false;
        int curLen = 32;

        int[] bitVals = new int[21];
        int[] bitHalf = new int[21];
        bitVals[0] = 1; bitHalf[0] = 16;
        bitVals[1] = 0; bitHalf[1] = 16;
        bitVals[2] = 0; bitHalf[2] = 16;
        bitVals[3] = 0; bitHalf[3] = 16;
        bitVals[4] = 0; bitHalf[4] = 32;
        for (int i = 0; i < 8; i++) {
            bitVals[5 + i] = (addr8 >> (7 - i)) & 1;
            bitHalf[5 + i] = 16;
        }
        for (int i = 0; i < 8; i++) {
            bitVals[13 + i] = (cmd8 >> (7 - i)) & 1;
            bitHalf[13 + i] = 16;
        }

        for (int i = 0; i < 21; i++) {
            boolean first = (bitVals[i] == 1);
            boolean second = !first;
            int h = bitHalf[i];
            if (first == curMark) {
                curLen += h;
            } else {
                seq.add(curLen); totalCycles += curLen;
                curMark = first; curLen = h;
            }
            if (second == curMark) {
                curLen += h;
            } else {
                seq.add(curLen); totalCycles += curLen;
                curMark = second; curLen = h;
            }
        }
        seq.add(curLen); totalCycles += curLen;
        if (curMark) {
            seq.add(Math.max(1000, 3888 - totalCycles));
        } else {
            int lastIdx = seq.size() - 1;
            int prev = seq.get(lastIdx);
            seq.set(lastIdx, Math.max(1000, 3888 - (totalCycles - prev)));
        }
        return packG10(36000, seq, seq);
    }

    public static byte[] rc5(int addr5, int cmd6) {
        int bits = (1 << 13) | (1 << 12) | (0 << 11) | ((addr5 & 0x1F) << 6) | (cmd6 & 0x3F);
        List<Integer> seq = new ArrayList<>();
        int totalCycles = 0;
        boolean curMark = true;
        int curLen = 32;
        for (int i = 12; i >= 0; i--) {
            boolean bit = ((bits >> i) & 1) != 0;
            boolean first = !bit;
            boolean second = bit;
            if (first == curMark) {
                curLen += 32;
            } else {
                seq.add(curLen); totalCycles += curLen;
                curMark = first; curLen = 32;
            }
            if (second == curMark) {
                curLen += 32;
            } else {
                seq.add(curLen); totalCycles += curLen;
                curMark = second; curLen = 32;
            }
        }
        seq.add(curLen); totalCycles += curLen;
        if (curMark) {
            seq.add(Math.max(1000, 4104 - totalCycles));
        } else {
            int lastIdx = seq.size() - 1;
            int prev = seq.get(lastIdx);
            seq.set(lastIdx, Math.max(1000, 4104 - (totalCycles - prev)));
        }
        return packG10(36000, seq, seq);
    }

    public static byte[] panasonic(int dev, int sub, int cmd) {
        final int freq = 36700;
        int checksum = (dev ^ sub ^ cmd) & 0xFF;
        int[] bytes = new int[]{0x02, 0x20, dev & 0xFF, sub & 0xFF, cmd & 0xFF, checksum};

        List<Integer> frame = new ArrayList<>();
        int total = 0;
        int hdrM = usToCycles(3456, freq);
        int hdrS = usToCycles(1728, freq);
        int bitM = usToCycles(432, freq);
        int zeroS = usToCycles(432, freq);
        int oneS = usToCycles(1296, freq);

        frame.add(hdrM); frame.add(hdrS);
        total += hdrM + hdrS;
        for (int b : bytes) {
            for (int bit = 0; bit < 8; bit++) {
                int s = ((b >> bit) & 1) != 0 ? oneS : zeroS;
                frame.add(bitM); frame.add(s);
                total += bitM + s;
            }
        }
        int frameCycles = usToCycles(130000, freq);
        frame.add(bitM);
        frame.add(Math.max(usToCycles(40000, freq), frameCycles - total - bitM));
        return packG10(freq, frame, frame);
    }

    public static byte[] sharp(int addr5, int cmd8) {
        final int freq = 38000;
        int bitM = usToCycles(320, freq);
        int zeroS = usToCycles(680, freq);
        int oneS = usToCycles(1680, freq);
        int gapS = usToCycles(40000, freq);

        List<Integer> frame = new ArrayList<>();
        int normal = (addr5 & 0x1F) | ((cmd8 & 0xFF) << 5) | (1 << 13);
        int inverted = (addr5 & 0x1F) | (((~cmd8) & 0xFF) << 5) | (1 << 14);

        for (int i = 0; i < 15; i++) {
            frame.add(bitM);
            frame.add(((normal >> i) & 1) != 0 ? oneS : zeroS);
        }
        frame.add(bitM); frame.add(gapS);
        for (int i = 0; i < 15; i++) {
            frame.add(bitM);
            frame.add(((inverted >> i) & 1) != 0 ? oneS : zeroS);
        }
        frame.add(bitM); frame.add(gapS);
        return packG10(freq, frame, frame);
    }

    public static byte[] jvc(int addr8, int cmd8) {
        final int freq = 38000;
        int hdrM = usToCycles(8400, freq);
        int hdrS = usToCycles(4200, freq);
        int bitM = usToCycles(526, freq);
        int zeroS = usToCycles(526, freq);
        int oneS = usToCycles(1578, freq);
        int trailS = usToCycles(25000, freq);

        List<Integer> once = new ArrayList<>();
        once.add(hdrM); once.add(hdrS);
        List<Integer> body = new ArrayList<>();
        int data = ((cmd8 & 0xFF) << 8) | (addr8 & 0xFF);
        for (int i = 0; i < 16; i++) {
            body.add(bitM);
            body.add(((data >> i) & 1) != 0 ? oneS : zeroS);
        }
        body.add(bitM); body.add(trailS);
        once.addAll(body);
        return packG10(freq, once, body);
    }

    public static byte[] rca(int addr4, int cmd8, int freq) {
        int hdrM = usToCycles(4000, freq);
        int hdrS = usToCycles(4000, freq);
        int bitM = usToCycles(500, freq);
        int zeroS = usToCycles(1000, freq);
        int oneS = usToCycles(2000, freq);
        int trailS = usToCycles(8000, freq);

        int a = addr4 & 0x0F;
        int c = cmd8 & 0xFF;
        int na = (~a) & 0x0F;
        int nc = (~c) & 0xFF;
        int payload = (a << 20) | (c << 12) | (na << 8) | nc;

        List<Integer> frame = new ArrayList<>();
        frame.add(hdrM); frame.add(hdrS);
        for (int i = 23; i >= 0; i--) {
            frame.add(bitM);
            frame.add(((payload >> i) & 1) != 0 ? oneS : zeroS);
        }
        frame.add(bitM); frame.add(trailS);
        return packG10(freq, frame, frame);
    }
}
