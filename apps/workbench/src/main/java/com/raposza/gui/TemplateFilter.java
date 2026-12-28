// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import com.raposza.api.model.DataId;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Which templates the navigator leaves out, with their contracts - the
 * owner's request of 2026-12-18, for a ledger whose own contracts stand among
 * the network's.
 *
 * A pattern is matched against the name a row shows, `Module:Entity`, the
 * whole of it and whatever its case; `*` stands for any run of characters. So
 * `Splice*` leaves out every template whose module begins with it.
 *
 * ONLY WHAT IS SHOWN. The ledger is read as before, and the window still knows
 * every contract it read: a link opens a hidden one and CaQL names it.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T09:55:00Z
 */
final class TemplateFilter {

    /** Leaves out nothing. */
    static final TemplateFilter NONE = new TemplateFilter(List.of());

    private final List<String> lstText;

    private final List<Pattern> lstPattern = new ArrayList<>();


    /**
     * @param lstTextNew the patterns
     */
    TemplateFilter(List<String> lstTextNew) {
        this.lstText = List.copyOf(lstTextNew);
        for (String strText : lstText) {
            lstPattern.add(patternOf(strText));
        }
    }


    /**
     * @param strTyped what was typed: one pattern, or several with commas or
     *        blanks between them
     * @return the patterns in it, in order
     */
    static List<String> lstOf(String strTyped) {
        List<String> lstOut = new ArrayList<>();
        for (String strPart : strTyped.split("[,\\s]+")) {
            if (!strPart.isEmpty() && !lstOut.contains(strPart))
                lstOut.add(strPart);
        }
        return lstOut;
    }


    private static Pattern patternOf(String strText) {
        StringBuilder buf = new StringBuilder();
        for (String strPart : strText.split("\\*", -1)) {
            if (buf.length() > 0)
                buf.append(".*");
            // THE EMPTY PART IS QUOTED TOO, so that a leading star is seen as
            // a part that came before.
            buf.append(Pattern.quote(strPart));
        }
        return Pattern.compile(buf.toString(), Pattern.CASE_INSENSITIVE);
    }


    /**
     * @param idTemplate a template
     * @return whether it is left out
     */
    boolean isHidden(DataId idTemplate) {
        String strName = idTemplate == null ? null : idTemplate.shortName();
        if (strName == null)
            return false;
        for (Pattern pattern : lstPattern) {
            if (pattern.matcher(strName).matches())
                return true;
        }
        return false;
    }


    boolean isEmpty() {
        return lstText.isEmpty();
    }


    List<String> lstText() {
        return lstText;
    }
}
