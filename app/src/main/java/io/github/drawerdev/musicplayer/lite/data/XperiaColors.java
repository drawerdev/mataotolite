package io.github.drawerdev.musicplayer.lite.data;

import android.os.Build;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class XperiaColors {

    public static final int[] PRESET_COLORS = {
            0xFFD80073,
            0xFF00BCD4,
            0xFF0ABAB5,
            0xFF81D8D0,
            0xFF2196F3,
            0xFF9C27B0,
            0xFFE91E63,
            0xFFF44336,
            0xFFFF9800,
            0xFF4CAF50,
            0xFFFFEB3B,
            0xFFFFFFFF
    };

    public static final int MARK_NONE = 0;
    public static final int MARK_THIS_MODEL = 1;
    public static final int MARK_THIS_DEVICE = 2;

    public static final class SecretColor {
        public final String name;
        public final int color;
        public final Set<String> models;

        public SecretColor(String name, int color, Set<String> models) {
            this.name = name;
            this.color = color;
            this.models = models;
        }
    }

    public static final List<SecretColor> SECRET_COLORS;
    private static final Map<String, Map<Integer, String>> SONY_COLOR_IDS;

    private static Set<String> setOf(String... items) {
        return new HashSet<String>(Arrays.asList(items));
    }

    private static Set<String> union(Set<String>... sets) {
        Set<String> out = new HashSet<String>();
        for (int i = 0; i < sets.length; i++) {
            out.addAll(sets[i]);
        }
        return out;
    }

    static {
        Set<String> Z = setOf("C6602", "C6603", "C6606", "C6616", "SO-02E");
        Set<String> Z1 = setOf("C6902", "C6903", "C6906", "C6943", "SO-01F", "SOL23");
        Set<String> Z1F = setOf("D5503", "SO-02F");
        Set<String> Z2 = setOf("D6502", "D6503", "D6543", "SO-03F");
        Set<String> Z3_GLOBAL = setOf("D6603", "D6616", "D6633", "D6643", "D6653", "D6683");
        Set<String> Z3_JP = setOf("SO-01G", "SOL26", "401SO");
        Set<String> Z3 = union(Z3_GLOBAL, Z3_JP);
        Set<String> Z3V = setOf("D6708");
        Set<String> Z3C = setOf("D5803", "D5833", "SO-02G");
        Set<String> Z4 = setOf("E6553", "E6533", "SO-03G", "SOV31", "402SO");
        Set<String> Z4V = setOf("E6508");
        Set<String> Z5_GLOBAL = setOf("E6603", "E6633", "E6653", "E6683");
        Set<String> Z5 = union(Z5_GLOBAL, setOf("SO-01H", "SOV32", "501SO"));
        Set<String> Z5C = setOf("E5803", "E5823", "SO-02H");
        Set<String> Z5P_GLOBAL = setOf("E6833", "E6853", "E6883");
        Set<String> Z5P = union(Z5P_GLOBAL, setOf("SO-03H"));
        Set<String> X = setOf("F5121", "F5122");
        Set<String> XP = setOf("F8131", "F8132", "SO-04H", "SOV33", "502SO");
        Set<String> XC = setOf("F5321", "SO-02J");
        Set<String> XZ = setOf("F8331", "F8332", "SO-01J", "SOV34", "601SO");
        Set<String> XZS_JP = setOf("SO-03J", "SOV35", "602SO");
        Set<String> XZS = union(setOf("G8231", "G8232"), XZS_JP);
        Set<String> XZP_GLOBAL = setOf("G8141", "G8142");
        Set<String> XZP = union(XZP_GLOBAL, setOf("SO-04J"));
        Set<String> XZ1 = setOf("G8341", "G8342", "G8343", "SO-01K", "SOV36", "701SO");
        Set<String> XZ1C = setOf("G8441", "SO-02K");
        Set<String> XZ2 = setOf("H8216", "H8266", "H8276", "H8296", "SO-03K", "SOV37", "702SO");
        Set<String> XZ2C = setOf("H8314", "H8324", "SO-05K");
        Set<String> XZ2P = setOf("H8116", "H8166", "SO-04K", "SOV38");
        Set<String> XZ3 = setOf("H8416", "H9436", "H9493", "SO-01L", "SOV39", "801SO");
        Set<String> X1 = setOf("J8110", "J8170", "J9110", "SO-03L", "SOV40", "802SO");
        Set<String> X5 = setOf("J8210", "J8270", "J9210", "SO-01M", "SOV41", "901SO");
        Set<String> X1_II = setOf("XQ-AT51", "XQ-AT52", "SO-51A", "SOG01");
        Set<String> X5_II = setOf("XQ-AS52", "XQ-AS72", "SO-52A", "SOG02", "A002SO");
        Set<String> X1_III = setOf("XQ-BC52", "XQ-BC62", "XQ-BC72", "SO-51B", "SOG03", "A101SO");
        Set<String> X5_III = setOf("XQ-BQ52", "XQ-BQ62", "XQ-BQ72", "SO-53B", "SOG05", "A103SO");
        Set<String> X1_IV = setOf("XQ-CT54", "XQ-CT72", "SO-51C", "SOG06", "A201SO");
        Set<String> X5_IV = setOf("XQ-CQ54", "XQ-CQ72", "SO-54C", "SOG09", "A204SO");
        Set<String> X1_V = setOf("XQ-DQ54", "XQ-DQ72", "SO-51D", "SOG10", "A301SO");
        Set<String> X5_V = setOf("XQ-DE54", "XQ-DE72", "SO-53D", "SOG12");
        Set<String> X1_VI = setOf("XQ-EC54", "XQ-EC72", "SO-51E", "SOG13", "A401SO");

        List<SecretColor> list = new ArrayList<SecretColor>(52);
        list.add(new SecretColor("White", 0xFFF2F2EF, union(Z, Z1, Z1F, Z2, Z3, Z3V, Z3C, Z4, Z4V, Z5, Z5C, X, XP, XC, X1)));
        list.add(new SecretColor("Purple", 0xFF6E4F8E, union(Z, Z1, Z2, Z3_GLOBAL, X1, X1_II)));
        list.add(new SecretColor("Lime", 0xFFD4DC50, Z1F));
        list.add(new SecretColor("Pink", 0xFFEDB8C0, union(Z1F, Z5_GLOBAL, setOf("SO-01H", "SOV32"), Z5P_GLOBAL, X5_II, X5_III)));
        list.add(new SecretColor("Copper", 0xFFB87B5B, union(Z3, Z4)));
        list.add(new SecretColor("Silver Green", 0xFFA9B8AE, Z3));
        list.add(new SecretColor("Orange", 0xFFEC6B2D, Z3C));
        list.add(new SecretColor("Green", 0xFF9CCDA6, Z3C));
        list.add(new SecretColor("Aqua Green", 0xFF8ECDBE, Z4));
        list.add(new SecretColor("Gold", 0xFFD9C39A, union(Z5, Z5P_GLOBAL)));
        list.add(new SecretColor("Green", 0xFFB4C9AE, union(Z5, X5_III)));
        list.add(new SecretColor("Yellow", 0xFFF3D547, Z5C));
        list.add(new SecretColor("Coral", 0xFFF08A75, Z5C));
        list.add(new SecretColor("Chrome", 0xFFBFC6CC, Z5P));
        list.add(new SecretColor("Rose Gold", 0xFFE6C3B3, union(X, XP)));
        list.add(new SecretColor("Lime Gold", 0xFFD8D3A0, union(X, XP)));
        list.add(new SecretColor("Mist Blue", 0xFF9FB4C7, XC));
        list.add(new SecretColor("Soft Pink", 0xFFF1C6C8, setOf("SO-02J")));
        list.add(new SecretColor("Platinum", 0xFFB9BCC0, XZ));
        list.add(new SecretColor("Forest Blue", 0xFF3A6680, XZ));
        list.add(new SecretColor("Deep Pink", 0xFFC8406F, XZ));
        list.add(new SecretColor("Warm Silver", 0xFFD6CFC4, union(XZS, XZ1)));
        list.add(new SecretColor("Ice Blue", 0xFFA9C9DE, XZS));
        list.add(new SecretColor("Citrus", 0xFFD7D96A, XZS_JP));
        list.add(new SecretColor("Luminous Chrome", 0xFFCDD3DA, XZP));
        list.add(new SecretColor("Rosso", 0xFFB0182A, setOf("SO-04J")));
        list.add(new SecretColor("Bronze Pink", 0xFFC9958A, XZP_GLOBAL));
        list.add(new SecretColor("Moonlit Blue", 0xFF3E5A8A, XZ1));
        list.add(new SecretColor("Venus Pink", 0xFFE8B9AE, XZ1));
        list.add(new SecretColor("White Silver", 0xFFD0D3D6, union(XZ1C, XZ2C, XZ3)));
        list.add(new SecretColor("Horizon Blue", 0xFF7FA8C9, XZ1C));
        list.add(new SecretColor("Twilight Pink", 0xFFE7B2B4, XZ1C));
        list.add(new SecretColor("Liquid Silver", 0xFFC3C6C9, XZ2));
        list.add(new SecretColor("Deep Green", 0xFF3F6E64, XZ2));
        list.add(new SecretColor("Ash Pink", 0xFFD7AFB0, XZ2));
        list.add(new SecretColor("Moss Green", 0xFF5F7F62, XZ2C));
        list.add(new SecretColor("Coral Pink", 0xFFF2A496, XZ2C));
        list.add(new SecretColor("Chrome Silver", 0xFFB8BEC4, XZ2P));
        list.add(new SecretColor("Forest Green", 0xFF3E6E5A, XZ3));
        list.add(new SecretColor("Bordeaux Red", 0xFF8E2A3A, union(XZ3, X5)));
        list.add(new SecretColor("Grey", 0xFF8E9298, union(X1, X5, X5_II)));
        list.add(new SecretColor("Blue", 0xFF3B5B8C, union(X5, X5_II, X5_V)));
        list.add(new SecretColor("Frosted Purple", 0xFF6B587E, union(X1_III, X1_IV)));
        list.add(new SecretColor("Frosted Gray", 0xFF9BA0A6, X1_III));
        list.add(new SecretColor("Frosted Silver", 0xFFC8CDD2, X5_III));
        list.add(new SecretColor("Ice White", 0xFFECEFF1, X1_IV));
        list.add(new SecretColor("Ecru White", 0xFFEAE5DC, X5_IV));
        list.add(new SecretColor("Green", 0xFF4A6B5D, X5_IV));
        list.add(new SecretColor("Khaki Green", 0xFF5A6B5C, union(X1_V, X1_VI)));
        list.add(new SecretColor("Platinum Silver", 0xFFC2C6CA, union(X1_V, X5_V, X1_VI)));
        list.add(new SecretColor("Scarlet", 0xFFC83238, X1_VI));
        SECRET_COLORS = Collections.unmodifiableList(list);

        SONY_COLOR_IDS = new HashMap<String, Map<Integer, String>>();
        Map<Integer, String> so02j = new HashMap<Integer, String>();
        so02j.put(15, "White");
        SONY_COLOR_IDS.put("SO-02J", so02j);

        Map<Integer, String> so02h = new HashMap<Integer, String>();
        so02h.put(10, "Coral");
        SONY_COLOR_IDS.put("SO-02H", so02h);
    }

    public static final boolean IS_XPERIA = Build.MANUFACTURER != null && Build.MANUFACTURER.equalsIgnoreCase("Sony");
    private static final String MODEL = Build.MODEL != null ? Build.MODEL.trim().toUpperCase(Locale.US) : "";
    private static String deviceColorNameCache;
    private static boolean deviceColorChecked = false;
    private static List<SecretColor> orderedCache;

    private XperiaColors() {}

    private static String getDeviceColorName() {
        if (deviceColorChecked) return deviceColorNameCache;
        deviceColorChecked = true;
        if (!IS_XPERIA) return null;
        try {
            Class<?> cls = Class.forName("android.os.SystemProperties");
            Method get = cls.getMethod("get", String.class);
            Object val = get.invoke(null, "ro.sony.color_id");
            if (val instanceof String) {
                int id = Integer.parseInt(((String) val).trim());
                Map<Integer, String> map = SONY_COLOR_IDS.get(MODEL);
                if (map != null) {
                    deviceColorNameCache = map.get(id);
                }
            }
        } catch (Throwable ignored) {
        }
        return deviceColorNameCache;
    }

    public static int markOf(SecretColor color) {
        if (!color.models.contains(MODEL)) return MARK_NONE;
        String devColor = getDeviceColorName();
        if (devColor != null && devColor.equals(color.name)) return MARK_THIS_DEVICE;
        return MARK_THIS_MODEL;
    }

    public static synchronized List<SecretColor> getOrderedColors() {
        if (orderedCache != null) return orderedCache;
        List<SecretColor> sorted = new ArrayList<SecretColor>(SECRET_COLORS);
        Collections.sort(sorted, new Comparator<SecretColor>() {
            @Override
            public int compare(SecretColor a, SecretColor b) {
                int ra = rank(markOf(a));
                int rb = rank(markOf(b));
                return ra < rb ? -1 : (ra > rb ? 1 : 0);
            }

            private int rank(int mark) {
                if (mark == MARK_THIS_DEVICE) return 0;
                if (mark == MARK_THIS_MODEL) return 1;
                return 2;
            }
        });
        orderedCache = Collections.unmodifiableList(sorted);
        return orderedCache;
    }
}
