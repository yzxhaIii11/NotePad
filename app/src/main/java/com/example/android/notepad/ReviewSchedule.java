package com.example.android.notepad;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

final class ReviewSchedule {
    static final int HARD = 0;
    static final int NORMAL = 1;
    static final int FAMILIAR = 2;
    private static final int[] INTERVALS = {1, 3, 7, 14, 30};

    private ReviewSchedule() {}

    static String today() {
        return dateOf(System.currentTimeMillis(), TimeZone.getDefault());
    }

    static String daysFromToday(int offsetDays) {
        Calendar calendar = calendarAt(System.currentTimeMillis(), TimeZone.getDefault());
        calendar.add(Calendar.DAY_OF_YEAR, offsetDays);
        return format(calendar);
    }

    static String dateOf(long timestamp, TimeZone zone) {
        return format(calendarAt(timestamp, zone));
    }

    static NextReview next(int level, int rating, long reviewedAt, TimeZone zone) {
        if (level < 0 || level >= INTERVALS.length || rating < HARD || rating > FAMILIAR) {
            throw new IllegalArgumentException("Invalid review level or rating");
        }
        int nextLevel = rating == HARD ? 0 : Math.min(INTERVALS.length - 1, level + rating);
        int days = INTERVALS[nextLevel];
        Calendar calendar = calendarAt(reviewedAt, zone);
        calendar.add(Calendar.DAY_OF_YEAR, days);
        return new NextReview(nextLevel, days, format(calendar));
    }

    private static Calendar calendarAt(long timestamp, TimeZone zone) {
        Calendar calendar = new GregorianCalendar(zone, Locale.ROOT);
        calendar.setTimeInMillis(timestamp);
        return calendar;
    }

    private static String format(Calendar calendar) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH));
    }

    static final class NextReview {
        final int level;
        final int days;
        final String dueOn;

        NextReview(int level, int days, String dueOn) {
            this.level = level;
            this.days = days;
            this.dueOn = dueOn;
        }
    }
}
