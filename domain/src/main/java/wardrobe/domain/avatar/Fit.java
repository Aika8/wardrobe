package wardrobe.domain.avatar;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import wardrobe.domain.ItemType;

/**
 * Does a garment of a given size fit a figure? Integer millimetres only. Girths compare the garment with the body
 * plus ease: below body + minimum ease is {@link FitNote.Kind#TOO_TIGHT}, above body + maximum ease is
 * {@link FitNote.Kind#TOO_LOOSE}; exactly at either limit fits. Sleeve is compared with the arm and inseam with the
 * inseam, each within ± a tolerance (exactly at the tolerance fits). Only the fields relevant to the item type are
 * checked; an absent field gives no note. Outerwear is worn over other clothes, so both its girth limits move up by
 * {@link #OUTERWEAR_LAYER_EASE}, and its sleeve may be longer than the arm by {@link #OUTERWEAR_SLEEVE_ALLOWANCE} more
 * (on the long side only: a coat sleeve covers the shirt cuff). On a top, a dress or outerwear the waist is checked for {@link FitNote.Kind#TOO_TIGHT}
 * only: a straight cut is not loose at the waist. Eases and tolerances are starting values for Aika to tune
 * (DECISIONS.md, WR-018, AUTO-20261202-9,
 * AUTO-20261204-5) and live only here.
 */
public final class Fit {

    public static final int MIN_EASE_CHEST = 40;
    public static final int MIN_EASE_WAIST = 20;
    public static final int MIN_EASE_HIPS = 30;
    public static final int MAX_EASE = 200;
    public static final int SLEEVE_TOLERANCE = 30;
    public static final int INSEAM_TOLERANCE = 30;
    public static final int OUTERWEAR_LAYER_EASE = 80;
    public static final int OUTERWEAR_SLEEVE_ALLOWANCE = 30;

    private static final Set<FitNote.Part> UPPER = Set.of(FitNote.Part.CHEST, FitNote.Part.WAIST, FitNote.Part.SLEEVE);
    private static final Set<FitNote.Part> LOWER = Set.of(FitNote.Part.WAIST, FitNote.Part.HIPS, FitNote.Part.INSEAM);
    private static final Set<FitNote.Part> WHOLE =
            Set.of(FitNote.Part.CHEST, FitNote.Part.WAIST, FitNote.Part.HIPS, FitNote.Part.SLEEVE);

    private Fit() {
    }

    /** The parts of a garment that the fit check looks at for an item type. */
    public static Set<FitNote.Part> relevantParts(ItemType type) {
        return switch (type) {
            case TOP -> UPPER;
            case BOTTOM -> LOWER;
            case DRESS, OUTERWEAR -> WHOLE;
            case SHOES, ACCESSORY -> Set.of();
        };
    }

    /** Fit notes for this garment on this figure, in part order (chest, waist, hips, sleeve, inseam); empty = fits. */
    public static List<FitNote> check(Measurements body, ItemType type, GarmentSize size) {
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(size, "size");
        Set<FitNote.Part> parts = relevantParts(type);
        int layer = type == ItemType.OUTERWEAR ? OUTERWEAR_LAYER_EASE : 0;
        int sleeveAllowance = type == ItemType.OUTERWEAR ? OUTERWEAR_SLEEVE_ALLOWANCE : 0;
        boolean waistCanBeLoose = type == ItemType.BOTTOM;
        List<FitNote> notes = new ArrayList<>();
        if (parts.contains(FitNote.Part.CHEST)) {
            girth(notes, FitNote.Part.CHEST, size.chest(), body.chest(), MIN_EASE_CHEST, layer, true);
        }
        if (parts.contains(FitNote.Part.WAIST)) {
            girth(notes, FitNote.Part.WAIST, size.waist(), body.waist(), MIN_EASE_WAIST, layer, waistCanBeLoose);
        }
        if (parts.contains(FitNote.Part.HIPS)) {
            girth(notes, FitNote.Part.HIPS, size.hips(), body.hips(), MIN_EASE_HIPS, layer, true);
        }
        if (parts.contains(FitNote.Part.SLEEVE)) {
            length(notes, FitNote.Part.SLEEVE, size.sleeve(), body.arm(), SLEEVE_TOLERANCE,
                    sleeveAllowance, FitNote.Kind.SLEEVE_SHORT, FitNote.Kind.SLEEVE_LONG);
        }
        if (parts.contains(FitNote.Part.INSEAM)) {
            length(notes, FitNote.Part.INSEAM, size.inseam(), body.inseam(), INSEAM_TOLERANCE,
                    0, FitNote.Kind.LEG_SHORT, FitNote.Kind.LEG_LONG);
        }
        return List.copyOf(notes);
    }

    private static void girth(List<FitNote> notes, FitNote.Part part, OptionalInt garment, int body, int minEase,
            int layer, boolean canBeLoose) {
        if (garment.isEmpty()) {
            return;
        }
        int g = garment.getAsInt();
        if (g < body + minEase + layer) {
            notes.add(new FitNote(FitNote.Kind.TOO_TIGHT, part));
        } else if (canBeLoose && g > body + MAX_EASE + layer) {
            notes.add(new FitNote(FitNote.Kind.TOO_LOOSE, part));
        }
    }

    private static void length(List<FitNote> notes, FitNote.Part part, OptionalInt garment, int body, int tolerance,
            int longAllowance, FitNote.Kind shortKind, FitNote.Kind longKind) {
        if (garment.isEmpty()) {
            return;
        }
        int g = garment.getAsInt();
        if (g < body - tolerance) {
            notes.add(new FitNote(shortKind, part));
        } else if (g > body + tolerance + longAllowance) {
            notes.add(new FitNote(longKind, part));
        }
    }
}
