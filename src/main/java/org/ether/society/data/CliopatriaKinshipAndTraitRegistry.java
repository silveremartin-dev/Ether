/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.data;

import java.awt.Color;

import static org.ether.society.data.CliopatriaCulturalTaxonomyRegistry.normalize;

/**
 * Kinship family systems and 4D cliodynamic trait vector mappings for historical polities.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class CliopatriaKinshipAndTraitRegistry {

    private CliopatriaKinshipAndTraitRegistry() {}

    /**
     * Map historical polity name to authentic Kinship / Family System color (Todd / Murdock taxonomy).
     */
    public static Color getPolityKinshipColor(String name, String seshatId) {
        if (name == null) return new Color(0x64748B);
        String lower = normalize(name);

        // 1. Absolute Nuclear Family (#3B82F6)
        if (lower.contains("great britain") || lower.contains("kingdom of great britain") ||
            lower.contains("british") || lower.contains("england") || lower.contains("united kingdom") ||
            lower.contains("denmark") || lower.contains("netherland") || lower.contains("dutch") ||
            lower.contains("batavia") || lower.contains("new south wales") || lower.contains("cape colony") ||
            lower.contains("united states") || lower.contains("canada")) return new Color(0x3B82F6);

        // 2. Egalitarian Nuclear Family (#EC4899)
        if (lower.contains("french") || lower.contains("france") || lower.contains("consulate") ||
            lower.contains("spain") || lower.contains("spanish") || lower.contains("portug") ||
            lower.contains("italy") || lower.contains("sardinia") || lower.contains("naples") ||
            lower.contains("tuscany") || lower.contains("papal") || lower.contains("cisalpine") ||
            lower.contains("cispadane") || lower.contains("poland") || lower.contains("romania") ||
            lower.contains("greece") || lower.contains("mexico") || lower.contains("colombia") ||
            lower.contains("peru") || lower.contains("chile") || lower.contains("brazil")) return new Color(0xEC4899);

        // 3. Stem Family (Famille Souche / Patrilocal Primogeniture) (#EAB308)
        if (lower.contains("prussia") || lower.contains("brandenburg") || lower.contains("germany") ||
            lower.contains("bavaria") || lower.contains("saxony") || lower.contains("hanover") ||
            lower.contains("austria") || lower.contains("habsburg") || lower.contains("sweden") ||
            lower.contains("norway") || lower.contains("switzerland") || lower.contains("swiss") ||
            lower.contains("japan") || lower.contains("tokugawa") || lower.contains("edo") ||
            lower.contains("korea") || lower.contains("joseon") || lower.contains("finland")) return new Color(0xEAB308);

        // 4. Communitarian Exogamous Family (#EF4444)
        if (lower.contains("russia") || lower.contains("russian") || lower.contains("muscovy") ||
            lower.contains("serbia") || lower.contains("bulgaria") || lower.contains("china") ||
            lower.contains("qing") || lower.contains("vietnam") || lower.contains("albania") ||
            lower.contains("mongol") || lower.contains("tibet") || lower.contains("manchu")) return new Color(0xEF4444);

        // 5. Anomic Family (#8B5CF6)
        if (lower.contains("cambodia") || lower.contains("khmer") || lower.contains("laos") ||
            lower.contains("thailand") || lower.contains("siam") || lower.contains("burma") ||
            lower.contains("indonesia") || lower.contains("philippines")) return new Color(0x8B5CF6);

        // 6. Communitarian Endogamous Family (#10B981)
        if (lower.contains("ottoman") || lower.contains("turk") || lower.contains("egypt") ||
            lower.contains("morocco") || lower.contains("algeria") || lower.contains("dey") ||
            lower.contains("tunis") || lower.contains("tripolitania") || lower.contains("karamanli") ||
            lower.contains("persia") || lower.contains("qajar") || lower.contains("iran") ||
            lower.contains("durrani") || lower.contains("afghan") || lower.contains("kazakh") ||
            lower.contains("bukhara") || lower.contains("khiva") || lower.contains("kokand")) return new Color(0x10B981);

        // 7. Gotra Exogamous Patrilineal Joint Family (#F59E0B)
        if (lower.contains("maratha") || lower.contains("mughal") || lower.contains("sikh") ||
            lower.contains("awadh") || lower.contains("bengal") || lower.contains("carnatic") ||
            lower.contains("mysore") || lower.contains("travancore") || lower.contains("nepal") ||
            lower.contains("india") || lower.contains("hyderabad")) return new Color(0xF59E0B);

        // 8. Bilateral Matrifocal & Malay Nusantara (#06B6D4)
        if (lower.contains("siam") || lower.contains("rattanakosin") || lower.contains("burma") ||
            lower.contains("konbaung") || lower.contains("khmer") || lower.contains("cambodia") ||
            lower.contains("chiangmai") || lower.contains("luang phrabang") || lower.contains("vientiane") ||
            lower.contains("champasak") || lower.contains("banjar") || lower.contains("aceh") ||
            lower.contains("johor") || lower.contains("yogyakarta") || lower.contains("surakarta") ||
            lower.contains("banten") || lower.contains("brunei") || lower.contains("bali") ||
            lower.contains("hawai") || lower.contains("merina") || lower.contains("madagascar") ||
            lower.contains("malay") || lower.contains("malacca") || lower.contains("selangor") ||
            lower.contains("kedah") || lower.contains("negeri sembilan") || lower.contains("pontianak") ||
            lower.contains("mempawah") || lower.contains("sambas") || lower.contains("sukadana") ||
            lower.contains("bima") || lower.contains("bone") || lower.contains("palembang") ||
            lower.contains("jambi") || lower.contains("maguindanao") || lower.contains("sulu") ||
            lower.contains("septinsular")) return new Color(0x06B6D4);

        // 9. African Segmentary Lineages (#15803D)
        if (lower.contains("sokoto") || lower.contains("bornu") || lower.contains("oyo") ||
            lower.contains("ashanti") || lower.contains("bamana") || lower.contains("wadai") ||
            lower.contains("darfur") || lower.contains("funj") || lower.contains("lunda") ||
            lower.contains("kongo") || lower.contains("zulu") || lower.contains("xhosa") ||
            lower.contains("dahomey") || lower.contains("ethiopia")) return new Color(0x15803D);

        // 10. Caucasian Mountain Clan Lineages (#84CC16)
        if (lower.contains("georgia") || lower.contains("guria") || lower.contains("imereti") ||
            lower.contains("mingrelia") || lower.contains("abkhazia") || lower.contains("svaneti")) return new Color(0x84CC16);

        return new Color(0x8B5CF6);
    }
}
