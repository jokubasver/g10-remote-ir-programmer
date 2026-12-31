package com.dopinder.g10ir;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fetches device indexes and CSV code sets from probonopd/irdb on GitHub.
 */
public final class IrdbClient {

    private static final String BASE_URL = "https://raw.githubusercontent.com/probonopd/irdb/master/codes/";

    public static final class CodeEntry {
        public final String brand;
        public final String deviceType;
        public final String fileName;
        public final String relPath;

        public CodeEntry(String brand, String deviceType, String fileName, String relPath) {
            this.brand = brand;
            this.deviceType = deviceType;
            this.fileName = fileName;
            this.relPath = relPath;
        }

        public boolean isTvOrAudio() {
            String d = deviceType.toLowerCase(Locale.US);
            return d.contains("tv") || d.contains("sound") || d.contains("receiver")
                || d.contains("amp") || d.contains("audio") || d.contains("projector")
                || d.contains("tuner") || d.contains("home theater");
        }

        public String displayLabel() {
            return deviceType + "  (" + fileName.replace(".csv", "") + ")";
        }
    }

    private Map<String, List<CodeEntry>> cachedIndex;

    public synchronized Map<String, List<CodeEntry>> loadIndex() throws Exception {
        if (cachedIndex != null) return cachedIndex;

        String raw = httpGet(BASE_URL + "index");
        Map<String, List<CodeEntry>> map = new LinkedHashMap<>();
        for (String line : raw.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || !line.endsWith(".csv")) continue;
            String[] parts = line.split("/");
            if (parts.length < 3) continue;
            String brand = parts[0];
            String devType = parts[1];
            String file = parts[parts.length - 1];
            List<CodeEntry> list = map.get(brand);
            if (list == null) {
                list = new ArrayList<>();
                map.put(brand, list);
            }
            list.add(new CodeEntry(brand, devType, file, line));
        }
        // Sort entries within each brand: TV first, then Audio/Receiver, then rest
        for (List<CodeEntry> list : map.values()) {
            Collections.sort(list, (a, b) -> {
                int pa = typePriority(a.deviceType);
                int pb = typePriority(b.deviceType);
                if (pa != pb) return Integer.compare(pa, pb);
                return a.displayLabel().compareToIgnoreCase(b.displayLabel());
            });
        }
        cachedIndex = map;
        return cachedIndex;
    }

    private static int typePriority(String t) {
        String tl = t.toLowerCase(Locale.US);
        if (tl.equals("tv")) return 0;
        if (tl.contains("tv")) return 1;
        if (tl.contains("sound") || tl.contains("receiver") || tl.contains("amp") || tl.contains("audio")) return 2;
        if (tl.contains("projector")) return 3;
        return 4;
    }

    public TvPresets.Preset loadPreset(CodeEntry entry) throws Exception {
        String encodedPath = encodePathSegments(entry.relPath);
        String csv = httpGet(BASE_URL + encodedPath);

        byte[] power = null, volUp = null, volDown = null, mute = null, input = null;
        int powerScore = 0, volUpScore = 0, volDownScore = 0, muteScore = 0, inputScore = 0;
        String detectedProto = null;
        int supportedRows = 0;
        int unsupportedRows = 0;

        for (String line : csv.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("functionname,")) continue;
            String[] cols = line.split(",");
            if (cols.length < 5) continue;
            String fnName = cols[0].trim();
            String proto = cols[1].trim();
            int dev, sub, fn;
            try {
                dev = Integer.parseInt(cols[2].trim());
                sub = Integer.parseInt(cols[3].trim());
                fn  = Integer.parseInt(cols[4].trim());
            } catch (NumberFormatException nfe) {
                continue;
            }
            if (fnName.isEmpty()) continue;

            byte[] enc = IrEncoder.encode(proto, dev, sub, fn);
            if (enc == null) {
                unsupportedRows++;
                if (detectedProto == null) detectedProto = proto + " (unsupported)";
                continue;
            }
            supportedRows++;
            if (detectedProto == null || detectedProto.contains("unsupported")) {
                detectedProto = proto + " • Dev " + dev + (sub >= 0 ? " / Sub " + sub : "");
            }

            String u = fnName.toUpperCase(Locale.US).replace('_', ' ').replaceAll("\\s+", " ").trim();

            int ps = scorePower(u);
            if (ps > powerScore) { powerScore = ps; power = enc; }

            int vus = scoreVolUp(u);
            if (vus > volUpScore) { volUpScore = vus; volUp = enc; }

            int vds = scoreVolDown(u);
            if (vds > volDownScore) { volDownScore = vds; volDown = enc; }

            int ms = scoreMute(u);
            if (ms > muteScore) { muteScore = ms; mute = enc; }

            int is = scoreInput(u);
            if (is > inputScore) { inputScore = is; input = enc; }
        }

        int found = (power != null ? 1 : 0) + (volUp != null ? 1 : 0)
            + (volDown != null ? 1 : 0) + (mute != null ? 1 : 0) + (input != null ? 1 : 0);

        String notes;
        if (found == 0 && unsupportedRows > 0 && supportedRows == 0) {
            notes = "Protocol in this IRDB file (" + detectedProto + ") is not yet supported. Try another code set.";
        } else if (found == 0) {
            notes = "No matching Power/Volume/Mute/Input functions found in this IRDB file.";
        } else {
            notes = "Loaded from probonopd/irdb (" + found + "/5 buttons found). Missing buttons are skipped.";
        }

        return new TvPresets.Preset(
            entry.brand + " — " + entry.displayLabel(),
            entry.brand,
            "Online",
            detectedProto != null ? detectedProto : "Unknown protocol",
            notes,
            TvPresets.fiveButtons(power, volUp, volDown, mute, input)
        );
    }

    private static int scorePower(String u) {
        if (u.equals("POWER") || u.equals("POWER TOGGLE") || u.equals("STANDBY")) return 100;
        if (u.equals("POWER ON/OFF") || u.equals("PWR")) return 90;
        if (u.contains("POWER") && !u.contains("OFF") && !u.contains("ON") && !u.contains("ZONE")) return 70;
        if (u.equals("POWER ON")) return 40;
        return 0;
    }

    private static int scoreVolUp(String u) {
        if (u.equals("VOLUME UP") || u.equals("VOL +") || u.equals("VOL+") || u.equals("VOLUME +") || u.equals("VOLUME+")) return 100;
        if (u.equals("VOL UP") || u.equals("VOLUME_UP")) return 95;
        if ((u.contains("VOL") && (u.contains("UP") || u.contains("+"))) && !u.contains("ZONE") && !u.contains("SUB")) return 70;
        return 0;
    }

    private static int scoreVolDown(String u) {
        if (u.equals("VOLUME DOWN") || u.equals("VOL -") || u.equals("VOL-") || u.equals("VOLUME -") || u.equals("VOLUME-")) return 100;
        if (u.equals("VOL DOWN") || u.equals("VOLUME_DOWN")) return 95;
        if ((u.contains("VOL") && (u.contains("DOWN") || u.contains("-"))) && !u.contains("ZONE") && !u.contains("SUB")) return 70;
        return 0;
    }

    private static int scoreMute(String u) {
        if (u.equals("MUTE") || u.equals("MUTING") || u.equals("MUTE TOGGLE")) return 100;
        if (u.contains("MUTE") && !u.contains("ZONE") && !u.contains("OFF") && !u.contains("ON")) return 70;
        return 0;
    }

    private static int scoreInput(String u) {
        if (u.equals("INPUT") || u.equals("SOURCE") || u.equals("AV") || u.equals("TV/AV") || u.equals("TV/VIDEO")) return 100;
        if (u.equals("INPUT SELECT") || u.equals("VIDEO") || u.equals("EXT") || u.equals("HDMI")) return 80;
        if ((u.contains("INPUT") || u.contains("SOURCE")) && !u.contains("ZONE")) return 60;
        return 0;
    }

    private static String encodePathSegments(String path) throws Exception {
        String[] segs = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segs.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(segs[i], "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent", "G10IrProgrammer/1.0");
        int code = conn.getResponseCode();
        if (code != 200) {
            throw new Exception("HTTP " + code + " for " + urlStr);
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } finally {
            conn.disconnect();
        }
        return sb.toString();
    }
}
