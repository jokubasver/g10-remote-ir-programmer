package com.dopinder.g10ir;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TvPresets {

    // Android keycodes mapped by the Google G10/G20 BLE IR service
    public static final int KEY_POWER    = 0x001A;
    public static final int KEY_VOL_UP   = 0x0018;
    public static final int KEY_VOL_DOWN = 0x0019;
    public static final int KEY_MUTE     = 0x00A4;
    public static final int KEY_INPUT    = 0x00B2;

    public static final int[] ALL_KEYS = new int[] {
        KEY_POWER, KEY_VOL_UP, KEY_VOL_DOWN, KEY_MUTE, KEY_INPUT
    };
    public static final String[] ALL_KEY_LABELS = new String[] {
        "Power", "Vol +", "Vol -", "Mute", "Input"
    };

    public static final class ButtonCode {
        public final int keyCode;
        public final String label;
        public final byte[] payload; // null = unavailable in this preset; byte[0] = clear key
        public ButtonCode(int keyCode, String label, byte[] payload) {
            this.keyCode = keyCode;
            this.label = label;
            this.payload = payload;
        }
    }

    public static final class Preset {
        public final String name;
        public final String brand;
        public final String category; // "TV", "Audio", "Online"
        public final String protocolInfo;
        public final String notes;
        public final List<ButtonCode> buttons; // always 5 in ALL_KEYS order
        public boolean suggested;

        public Preset(String name, String brand, String category, String protocolInfo, String notes, List<ButtonCode> buttons) {
            this.name = name;
            this.brand = brand;
            this.category = category;
            this.protocolInfo = protocolInfo;
            this.notes = notes;
            this.buttons = buttons;
        }
    }

    private TvPresets() {}

    public static List<Preset> builtIn(String detectedBrand) {
        List<Preset> list = new ArrayList<>();

        // --- TVs ---
        list.add(new Preset(
            "Samsung TV", "Samsung", "TV",
            "Samsung32 (NECx2) • 38 kHz • Addr 0x07",
            "Works with nearly all Samsung LCD/LED/QLED/OLED TVs.",
            fiveButtons(
                IrEncoder.samsung32(0x07, 0x02),
                IrEncoder.samsung32(0x07, 0x07),
                IrEncoder.samsung32(0x07, 0x0B),
                IrEncoder.samsung32(0x07, 0x0F),
                IrEncoder.samsung32(0x07, 0x01)
            )
        ));

        list.add(new Preset(
            "LG TV", "LG", "TV",
            "NEC • 38 kHz • Addr 0x04",
            "Works with nearly all LG LCD/LED/OLED/webOS TVs.",
            fiveButtons(
                IrEncoder.nec(0x04, 0x08),
                IrEncoder.nec(0x04, 0x02),
                IrEncoder.nec(0x04, 0x03),
                IrEncoder.nec(0x04, 0x09),
                IrEncoder.nec(0x04, 0x0B)
            )
        ));

        list.add(new Preset(
            "Sony TV (12-bit)", "Sony", "TV",
            "Sony SIRC 12-bit • 40 kHz • Addr 0x01",
            "Works with nearly all Sony Bravia TVs.",
            fiveButtons(
                IrEncoder.sony(12, 0x01, 0, 0x15),
                IrEncoder.sony(12, 0x01, 0, 0x12),
                IrEncoder.sony(12, 0x01, 0, 0x13),
                IrEncoder.sony(12, 0x01, 0, 0x14),
                IrEncoder.sony(12, 0x01, 0, 0x25)
            )
        ));

        list.add(new Preset(
            "Philips TV (RC6)", "Philips", "TV",
            "Philips RC6 Mode 0 • 36 kHz • Addr 0x00",
            "Standard for most Philips TVs (2005–present).",
            fiveButtons(
                IrEncoder.rc6(0x00, 0x0C),
                IrEncoder.rc6(0x00, 0x10),
                IrEncoder.rc6(0x00, 0x11),
                IrEncoder.rc6(0x00, 0x0D),
                IrEncoder.rc6(0x00, 0x38)
            )
        ));

        list.add(new Preset(
            "Philips TV (RC5)", "Philips", "TV",
            "Philips RC5 • 36 kHz • Addr 0x00",
            "Alternate code set for older Philips TVs if RC6 does not respond.",
            fiveButtons(
                IrEncoder.rc5(0x00, 0x0C),
                IrEncoder.rc5(0x00, 0x10),
                IrEncoder.rc5(0x00, 0x11),
                IrEncoder.rc5(0x00, 0x0D),
                IrEncoder.rc5(0x00, 0x38)
            )
        ));

        list.add(new Preset(
            "TCL / Roku TV", "TCL", "TV",
            "NEC Ext • 38 kHz • Addr 0xC7EA",
            "Standard IR code set for TCL Roku TVs and most Roku TVs.",
            fiveButtons(
                IrEncoder.necExt(0xC7EA, 0x17),
                IrEncoder.necExt(0xC7EA, 0x0F),
                IrEncoder.necExt(0xC7EA, 0x10),
                IrEncoder.necExt(0xC7EA, 0x20),
                IrEncoder.necExt(0xC7EA, 0x03)
            )
        ));

        list.add(new Preset(
            "TCL / Thomson TV (RCA)", "TCL", "TV",
            "RCA • 56 kHz • Addr 0x0F",
            "Code set for TCL Android/Google TVs and Thomson TVs.",
            fiveButtons(
                IrEncoder.rca(0x0F, 0x2A, 56000),
                IrEncoder.rca(0x0F, 0x2F, 56000),
                IrEncoder.rca(0x0F, 0x2E, 56000),
                IrEncoder.rca(0x0F, 0x3F, 56000),
                IrEncoder.rca(0x0F, 0x16, 56000)
            )
        ));

        list.add(new Preset(
            "Hisense TV", "Hisense", "TV",
            "NEC Ext • 38 kHz • Addr 0x04BF",
            "Works with most Hisense Android/Google/VIDAA TVs.",
            fiveButtons(
                IrEncoder.necExt(0x04BF, 0x0D),
                IrEncoder.necExt(0x04BF, 0x44),
                IrEncoder.necExt(0x04BF, 0x43),
                IrEncoder.necExt(0x04BF, 0x0E),
                IrEncoder.necExt(0x04BF, 0x12)
            )
        ));

        list.add(new Preset(
            "Vizio TV", "Vizio", "TV",
            "NEC • 38 kHz • Addr 0x04",
            "Works with most Vizio LCD/LED/SmartCast TVs.",
            fiveButtons(
                IrEncoder.nec(0x04, 0x08),
                IrEncoder.nec(0x04, 0x02),
                IrEncoder.nec(0x04, 0x03),
                IrEncoder.nec(0x04, 0x09),
                IrEncoder.nec(0x04, 0x2F)
            )
        ));

        list.add(new Preset(
            "Panasonic TV", "Panasonic", "TV",
            "Kaseikyo 48-bit • 36.7 kHz • Dev 0x80",
            "Works with nearly all Panasonic Viera / OLED TVs.",
            fiveButtons(
                IrEncoder.panasonic(0x80, 0x00, 0x3D),
                IrEncoder.panasonic(0x80, 0x00, 0x20),
                IrEncoder.panasonic(0x80, 0x00, 0x21),
                IrEncoder.panasonic(0x80, 0x00, 0x32),
                IrEncoder.panasonic(0x80, 0x00, 0x05)
            )
        ));

        list.add(new Preset(
            "Toshiba TV", "Toshiba", "TV",
            "NEC • 38 kHz • Addr 0x40",
            "Works with most Toshiba TVs.",
            fiveButtons(
                IrEncoder.nec(0x40, 0x12),
                IrEncoder.nec(0x40, 0x1A),
                IrEncoder.nec(0x40, 0x1E),
                IrEncoder.nec(0x40, 0x10),
                IrEncoder.nec(0x40, 0x0F)
            )
        ));

        list.add(new Preset(
            "Sharp TV", "Sharp", "TV",
            "Sharp 15-bit • 38 kHz • Addr 0x01",
            "Works with most Sharp Aquos TVs.",
            fiveButtons(
                IrEncoder.sharp(0x01, 0x16),
                IrEncoder.sharp(0x01, 0x14),
                IrEncoder.sharp(0x01, 0x15),
                IrEncoder.sharp(0x01, 0x17),
                IrEncoder.sharp(0x01, 0x13)
            )
        ));

        list.add(new Preset(
            "Insignia / Dynex TV", "Insignia", "TV",
            "NEC Ext • 38 kHz • Addr 0x0586",
            "Works with most Insignia and Dynex TVs.",
            fiveButtons(
                IrEncoder.necExt(0x0586, 0x0F),
                IrEncoder.necExt(0x0586, 0x04),
                IrEncoder.necExt(0x0586, 0x05),
                IrEncoder.necExt(0x0586, 0x16),
                IrEncoder.necExt(0x0586, 0x0E)
            )
        ));

        // --- Soundbars & AV Receivers ---
        list.add(new Preset(
            "Denon / Marantz AVR", "Denon", "Audio",
            "Denon 15-bit • 38 kHz • Addr 0x02",
            "Tip: uncheck Power/Input to program Vol+ / Vol- / Mute for your AVR only.",
            fiveButtons(
                IrEncoder.sharp(0x02, 0x50), // Power
                IrEncoder.sharp(0x02, 0x4D), // Vol+
                IrEncoder.sharp(0x02, 0x4C), // Vol-
                IrEncoder.sharp(0x02, 0x4B), // Mute
                IrEncoder.sharp(0x02, 0x52)  // Input (TV)
            )
        ));

        list.add(new Preset(
            "Yamaha AVR / Soundbar", "Yamaha", "Audio",
            "NEC • 38 kHz • Addr 0x7A",
            "Standard Yamaha receiver / soundbar main zone IR codes.",
            fiveButtons(
                IrEncoder.nec(0x7A, 0x1F), // Power
                IrEncoder.nec(0x7A, 0x1A), // Vol+
                IrEncoder.nec(0x7A, 0x1B), // Vol-
                IrEncoder.nec(0x7A, 0x1C), // Mute
                IrEncoder.nec(0x7A, 0x54)  // Input
            )
        ));

        list.add(new Preset(
            "Samsung Soundbar", "Samsung", "Audio",
            "Samsung32 • 38 kHz • Addr 0x2C",
            "Standard IR codes for Samsung HW-series soundbars.",
            fiveButtons(
                IrEncoder.samsung32(0x2C, 0x02), // Power
                IrEncoder.samsung32(0x2C, 0x07), // Vol+
                IrEncoder.samsung32(0x2C, 0x0B), // Vol-
                IrEncoder.samsung32(0x2C, 0x0F), // Mute
                IrEncoder.samsung32(0x2C, 0x01)  // Source
            )
        ));

        list.add(new Preset(
            "LG Soundbar", "LG", "Audio",
            "NEC • 38 kHz • Addr 0x2C",
            "Standard IR codes for LG soundbars.",
            fiveButtons(
                IrEncoder.nec(0x2C, 0x00), // Power
                IrEncoder.nec(0x2C, 0x02), // Vol+
                IrEncoder.nec(0x2C, 0x03), // Vol-
                IrEncoder.nec(0x2C, 0x09), // Mute
                IrEncoder.nec(0x2C, 0x0B)  // Function/Input
            )
        ));

        list.add(new Preset(
            "Vizio Soundbar", "Vizio", "Audio",
            "NEC • 38 kHz • Addr 0x04",
            "Standard IR codes for Vizio soundbars.",
            fiveButtons(
                IrEncoder.nec(0x04, 0x08),
                IrEncoder.nec(0x04, 0x02),
                IrEncoder.nec(0x04, 0x03),
                IrEncoder.nec(0x04, 0x09),
                IrEncoder.nec(0x04, 0x2F)
            )
        ));

        // Pin EDID-matched brand(s) to the top
        if (detectedBrand != null && !detectedBrand.isEmpty()) {
            String target = detectedBrand.toLowerCase(Locale.US);
            List<Preset> matched = new ArrayList<>();
            List<Preset> rest = new ArrayList<>();
            for (Preset p : list) {
                if (p.brand.toLowerCase(Locale.US).equals(target) && "TV".equals(p.category)) {
                    p.suggested = true;
                    matched.add(p);
                } else {
                    rest.add(p);
                }
            }
            matched.addAll(rest);
            return matched;
        }
        return list;
    }

    public static List<ButtonCode> fiveButtons(byte[] power, byte[] volUp, byte[] volDown, byte[] mute, byte[] input) {
        List<ButtonCode> b = new ArrayList<>(5);
        b.add(new ButtonCode(KEY_POWER,    "Power", power));
        b.add(new ButtonCode(KEY_VOL_UP,   "Vol +", volUp));
        b.add(new ButtonCode(KEY_VOL_DOWN, "Vol -", volDown));
        b.add(new ButtonCode(KEY_MUTE,     "Mute",  mute));
        b.add(new ButtonCode(KEY_INPUT,    "Input", input));
        return b;
    }
}
