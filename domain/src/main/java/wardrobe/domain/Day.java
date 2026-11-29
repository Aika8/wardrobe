package wardrobe.domain;

/**
 * A calendar day (proleptic Gregorian), counted as days since 1970-01-01 like {@code LocalDate.toEpochDay()}.
 * The domain may not use {@code java.time} (ArchUnit {@code domainIsPlainJava}); adapters convert with
 * {@code LocalDate.toEpochDay()} / {@code LocalDate.ofEpochDay(long)}. Years 1–9999 only, integer arithmetic only.
 */
public record Day(long epochDay) implements Comparable<Day> {

    /** Days from 0000-03-01 to 1970-01-01 in the days-from-civil algorithm. */
    private static final long SHIFT = 719_468L;
    private static final long FIRST = toEpochDay(1, 1, 1);
    private static final long LAST = toEpochDay(9999, 12, 31);

    public Day {
        if (epochDay < FIRST || epochDay > LAST) {
            throw new IllegalArgumentException("day out of range (years 1-9999): epoch day " + epochDay);
        }
    }

    /** The day {@code year-month-dayOfMonth}; throws {@link IllegalArgumentException} naming the bad part. */
    public static Day of(int year, int month, int dayOfMonth) {
        if (year < 1 || year > 9999) {
            throw new IllegalArgumentException("year must be 1-9999: " + year);
        }
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("month must be 1-12: " + month);
        }
        int length = lengthOfMonth(year, month);
        if (dayOfMonth < 1 || dayOfMonth > length) {
            throw new IllegalArgumentException(
                    "day of month must be 1-" + length + " for " + year + "-" + month + ": " + dayOfMonth);
        }
        return new Day(toEpochDay(year, month, dayOfMonth));
    }

    /** Strict {@code YYYY-MM-DD}: exactly 4, 2 and 2 ASCII digits, and a real day. */
    public static Day parse(String text) {
        if (text == null || text.length() != 10 || text.charAt(4) != '-' || text.charAt(7) != '-') {
            throw new IllegalArgumentException("day must be YYYY-MM-DD: " + text);
        }
        for (int i = 0; i < 10; i++) {
            char c = text.charAt(i);
            if (i != 4 && i != 7 && (c < '0' || c > '9')) {
                throw new IllegalArgumentException("day must be YYYY-MM-DD: " + text);
            }
        }
        return of(Integer.parseInt(text.substring(0, 4)), Integer.parseInt(text.substring(5, 7)),
                Integer.parseInt(text.substring(8, 10)));
    }

    public int year() {
        return civil()[0];
    }

    public int month() {
        return civil()[1];
    }

    public int dayOfMonth() {
        return civil()[2];
    }

    public Day plusDays(long days) {
        return new Day(Math.addExact(epochDay, days));
    }

    /** {@code later.epochDay - epochDay}; negative when {@code later} is before this day. */
    public long daysUntil(Day later) {
        return later.epochDay - epochDay;
    }

    @Override
    public int compareTo(Day other) {
        return Long.compare(epochDay, other.epochDay);
    }

    /** ISO {@code YYYY-MM-DD}, the form {@link #parse(String)} reads. */
    @Override
    public String toString() {
        int[] c = civil();
        return pad(c[0], 4) + "-" + pad(c[1], 2) + "-" + pad(c[2], 2);
    }

    private static String pad(int value, int width) {
        String s = Integer.toString(value);
        return "0".repeat(Math.max(0, width - s.length())) + s;
    }

    private static boolean isLeap(int year) {
        return year % 4 == 0 && (year % 100 != 0 || year % 400 == 0);
    }

    private static int lengthOfMonth(int year, int month) {
        return switch (month) {
            case 2 -> isLeap(year) ? 29 : 28;
            case 4, 6, 9, 11 -> 30;
            default -> 31;
        };
    }

    /** Days-from-civil (H. Hinnant), for years ≥ 1 so every division below is of non-negative numbers. */
    private static long toEpochDay(int year, int month, int day) {
        long y = month <= 2 ? year - 1 : year;
        long era = y / 400;
        long yearOfEra = y - era * 400;
        long monthFromMarch = month > 2 ? month - 3 : month + 9;
        long dayOfYear = (153 * monthFromMarch + 2) / 5 + day - 1;
        long dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear;
        return era * 146_097 + dayOfEra - SHIFT;
    }

    /** Civil-from-days (H. Hinnant): {year, month, dayOfMonth}. */
    private int[] civil() {
        long z = epochDay + SHIFT;          // ≥ 0 for every day in range
        long era = z / 146_097;
        long dayOfEra = z - era * 146_097;
        long yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365;
        long dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100);
        long monthFromMarch = (5 * dayOfYear + 2) / 153;
        int day = (int) (dayOfYear - (153 * monthFromMarch + 2) / 5 + 1);
        int month = (int) (monthFromMarch < 10 ? monthFromMarch + 3 : monthFromMarch - 9);
        int year = (int) (yearOfEra + era * 400 + (month <= 2 ? 1 : 0));
        return new int[] {year, month, day};
    }
}
