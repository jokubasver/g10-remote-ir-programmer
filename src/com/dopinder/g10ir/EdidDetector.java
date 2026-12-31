package com.dopinder.g10ir;

import android.app.Activity;
import android.hardware.display.DeviceProductInfo;
import android.view.Display;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reads HDMI EDID info via Display.getDeviceProductInfo() (API 31+, no special permissions)
 * to identify the connected TV brand and manufacture year.
 */
public final class EdidDetector {

    public static final class TvInfo {
        public final String displayName;
        public final String pnpId;
        public final String brand; // canonical brand name, or null if unknown
        public final int year;     // -1 if unknown

        public TvInfo(String displayName, String pnpId, String brand, int year) {
            this.displayName = displayName;
            this.pnpId = pnpId;
            this.brand = brand;
            this.year = year;
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            if (displayName != null && !displayName.isEmpty()) {
                sb.append(displayName);
            } else if (brand != null) {
                sb.append(brand).append(" TV");
            } else {
                return "No TV EDID detected";
            }
            if (year > 1990) {
                sb.append(" (").append(year).append(")");
            } else if (pnpId != null && !pnpId.isEmpty()) {
                sb.append(" [").append(pnpId).append("]");
            }
            return sb.toString();
        }
    }

    private static final Map<String, String> PNP_TO_BRAND = new HashMap<>();
    static {
        PNP_TO_BRAND.put("PHL", "Philips");
        PNP_TO_BRAND.put("SAM", "Samsung");
        PNP_TO_BRAND.put("GSM", "LG");
        PNP_TO_BRAND.put("LGD", "LG");
        PNP_TO_BRAND.put("SNY", "Sony");
        PNP_TO_BRAND.put("HEC", "Hisense");
        PNP_TO_BRAND.put("HIS", "Hisense");
        PNP_TO_BRAND.put("VIZ", "Vizio");
        PNP_TO_BRAND.put("MEI", "Panasonic");
        PNP_TO_BRAND.put("MAT", "Panasonic");
        PNP_TO_BRAND.put("PNS", "Panasonic");
        PNP_TO_BRAND.put("TSB", "Toshiba");
        PNP_TO_BRAND.put("TOS", "Toshiba");
        PNP_TO_BRAND.put("SHP", "Sharp");
        PNP_TO_BRAND.put("TCL", "TCL");
        PNP_TO_BRAND.put("RKU", "TCL");
        PNP_TO_BRAND.put("INS", "Insignia");
        PNP_TO_BRAND.put("JVC", "JVC");
        PNP_TO_BRAND.put("PIO", "Pioneer");
        PNP_TO_BRAND.put("ONK", "Onkyo");
        PNP_TO_BRAND.put("DEN", "Denon");
        PNP_TO_BRAND.put("YAM", "Yamaha");
        PNP_TO_BRAND.put("BOS", "Bose");
        PNP_TO_BRAND.put("AOC", "AOC");
        PNP_TO_BRAND.put("DEL", "Dell");
        PNP_TO_BRAND.put("BNQ", "BenQ");
        PNP_TO_BRAND.put("ACR", "Acer");
        PNP_TO_BRAND.put("ACI", "Asus");
        PNP_TO_BRAND.put("HWP", "HP");
    }

    private EdidDetector() {}

    public static TvInfo detect(Activity activity) {
        try {
            Display display = activity.getDisplay();
            if (display == null) return new TvInfo(null, null, null, -1);
            DeviceProductInfo info = display.getDeviceProductInfo();
            if (info == null) return new TvInfo(null, null, null, -1);

            String name = info.getName();
            String pnp = info.getManufacturerPnpId();
            int year = info.getModelYear();
            if (year <= 0) {
                year = info.getManufactureYear();
            }

            String brand = null;
            if (pnp != null) {
                brand = PNP_TO_BRAND.get(pnp.toUpperCase(Locale.US));
            }
            if (brand == null && name != null) {
                String nl = name.toLowerCase(Locale.US);
                for (String b : PNP_TO_BRAND.values()) {
                    if (nl.contains(b.toLowerCase(Locale.US))) {
                        brand = b;
                        break;
                    }
                }
            }
            return new TvInfo(name, pnp, brand, year);
        } catch (Exception e) {
            return new TvInfo(null, null, null, -1);
        }
    }
}
