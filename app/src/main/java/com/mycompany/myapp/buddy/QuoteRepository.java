package com.mycompany.myapp.buddy;

import java.util.Random;

/**
 * Offline collection of cute messages, study tips, and fun facts.
 */
public final class QuoteRepository {

    private static final String[] QUOTES = {
            "Small daily steps beat giant rare sprints.",
            "Hydration check! Your brain runs better with water.",
            "Focus for 25 minutes—I'll guard your desk!",
            "Rest your eyes for 20 seconds at something far away.",
            "Progress, not perfection. Keep going!",
            "Fun fact: Octopuses have three hearts and blue blood!",
            "Fun fact: Honey never spoils, even after 3,000 years!",
            "Fun fact: Sea otters hold hands when sleeping so they don't drift apart.",
            "Unclench your jaw and drop your shoulders—deep breath!",
            "One finished task feels better than ten started ones.",
            "Fun fact: A group of flamingos is called a flamboyance!",
            "Your desk looks cozy today. Let's get something done!"
    };

    private static final Random RANDOM = new Random();

    private QuoteRepository() {
    }

    public static String nextRandom(String previous) {
        String pick = QUOTES[RANDOM.nextInt(QUOTES.length)];
        if (QUOTES.length > 1 && pick.equals(previous)) {
            pick = QUOTES[(RANDOM.nextInt(QUOTES.length - 1) + 1) % QUOTES.length];
        }
        return pick;
    }
}
