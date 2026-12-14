package com.whitecloud233.modid.omniparticles.settings;

/** Plain Java 17, no client, server, save or Forge bootstrap needed. */
public final class BoardingPolicyCheck {
    public static void main(String[] args) {
        int checked = 0;
        for (int bits = 0; bits < 8; bits++) {
            boolean inherited = (bits & 1) != 0;
            boolean work = (bits & 2) != 0;
            boolean board = (bits & 4) != 0;
            boolean auto = BoardingPolicy.allows(null, inherited, work, board);
            // Bit values 6 and 7 are the only complete work + boarding preferences.
            if (auto != (inherited || bits >= 6))
                throw new AssertionError("wrong default for " + bits);
            if (BoardingPolicy.allows(Boolean.FALSE, inherited, work, board))
                throw new AssertionError("explicit denial ignored for " + bits);
            if (!BoardingPolicy.allows(Boolean.TRUE, inherited, work, board))
                throw new AssertionError("explicit opening ignored for " + bits);
            checked += 3;
        }
        System.out.println("BoardingPolicyCheck passed: " + checked + "/24");
    }
}
