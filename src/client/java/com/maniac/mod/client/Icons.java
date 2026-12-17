package com.maniac.mod.client;

/** Pixel icons. o outline, x base, h highlight, s shade, w white, k black, . transparent. */
final class Icons {
    static final String[] HEART = {
            "..ooo.ooo..",
            ".oxxxoxxxo.",
            "oxhhxxxxxxo",
            "oxhxxxxxxxo",
            "oxxxxxxxsso",
            ".oxxxxxxso.",
            "..oxxxxso..",
            "...oxxxo...",
            "....oxo....",
            ".....o....."};
    static final String[] BOLT = {
            "....ooo",
            "...ohxo",
            "..ohxo.",
            ".ohxxoo",
            ".oooxso",
            "...oxo.",
            "..oxo..",
            ".oxo...",
            ".oo...."};
    static final String[] PACK = {
            "...ooo...",
            "..ohhso..",
            ".ooooooo.",
            "ohhxxxxso",
            "ohxxxxxso",
            "ohxowoxso",
            "ohxxxxxso",
            "oxxxxxsso",
            ".ooooooo."};
    static final String[] SKULL = {
            ".ooooooo.",
            "ohhxxxxso",
            "ohxxxxxso",
            "oxkkxkkxo",
            "oxkkxkkxo",
            "oxxxoxxxo",
            ".oxxxxxo.",
            "..oxoxo..",
            "..ooooo.."};
    static final String[] SKULL_S = {
            ".ooooo.",
            "ohxxxso",
            "oxkxkxo",
            "oxkxkxo",
            ".oxxxo.",
            "..oxo..",
            "..o.o.."};
    static final String[] MAN = {
            "..ooo..",
            ".ohxxo.",
            ".oxxso.",
            "..ooo..",
            ".ohxxo.",
            "ohxxxso",
            "oxxxxso",
            "oxxoxso",
            ".oo.oo."};
    static final String[] SHIELD = {
            "ooooooo",
            "ohhxxso",
            "ohxxxso",
            "ohxxxso",
            "ohxxxso",
            ".ohxso.",
            ".oxxso.",
            "..oxo..",
            "...o..."};
    static final String[] DOOR = {
            "ooooooo",
            "ohhhhso",
            "ohxxxso",
            "ohxxxso",
            "ohxxwso",
            "ohxxxso",
            "ohxxxso",
            "ohxxxso",
            "ooooooo"};
    static final String[] BULB = {
            "..ooo..",
            ".ohhxo.",
            "ohhxxxo",
            "ohxxxso",
            "ohxxxso",
            ".oxxso.",
            "..oxo..",
            "..ooo..",
            "..oso..",
            "..ooo.."};
    static final String[] TRAP = {
            "o.o.o.o.o",
            "oxoxoxoxo",
            "ohxxxxxso",
            "ohxxxxxso",
            ".oxxxxso.",
            "..ooooo.."};
    static final String[] BOOT = {
            "..oooo..",
            "..ohxo..",
            "..ohxo..",
            "..oxxo..",
            ".ohxxooo",
            "ohxxxxxo",
            "ohxxxxso",
            "oooooooo"};
    static final String[] LEVER = {
            "....oo.",
            "...ohxo",
            "...oxo.",
            "..oxo..",
            "..oxo..",
            ".ooxoo.",
            "ohhhhso",
            "oxxxxso",
            "ooooooo"};
    static final String[] VENT = {
            "ooooooooo",
            "ohhhhhhso",
            "oxkkkkkxo",
            "ohxxxxxso",
            "oxkkkkkxo",
            "ohxxxxxso",
            "oxkkkkkxo",
            "ooooooooo"};
    static final String[] SNOW = {
            "....x....",
            ".x..x..x.",
            "..x.x.x..",
            "...xxx...",
            "xxxxhxxxx",
            "...xxx...",
            "..x.x.x..",
            ".x..x..x.",
            "....x...."};
    static final String[] FIRE = {
            "...o...",
            "..oxo..",
            "..oxxo.",
            ".oxhxxo",
            ".oxhxxo",
            "oxxhhxo",
            "oxhhhxo",
            "oxxhxso",
            ".ooooo."};
    static final String[] CLOCK = {
            "..ooooo..",
            ".ohhxxso.",
            "ohxxwxxso",
            "ohxxwxxso",
            "ohxxwwxso",
            "ohxxxxxso",
            "oxxxxxsso",
            ".oxxxsso.",
            "..ooooo.."};
    static final String[] COIN = {
            "..ooooo..",
            ".ohhhxso.",
            "ohhxxxsso",
            "ohxsssxso",
            "ohxsxsxso",
            "ohxsssxso",
            "oxxxxxsso",
            ".oxxxsso.",
            "..ooooo.."};
    static final String[] STAR = {
            "....o....",
            "...oxo...",
            "...oxo...",
            "ooooxoooo",
            "oxxxhxxxo",
            ".ooxxxoo.",
            "..oxxxo..",
            ".oxo.oxo.",
            ".oo...oo."};

    private Icons() {}

    static int w(String[] bm) { return bm[0].length(); }

    static int h(String[] bm) { return bm.length; }
}
