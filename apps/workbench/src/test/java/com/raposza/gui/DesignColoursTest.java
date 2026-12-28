// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * NO COLOUR OF THIS APPLICATION'S OWN: every one is a token of
 * `com.raposza.design.Tokens`, but for the one a user gives a participant in
 * the catalogue. A colour that is missing is added to the design package, for
 * every product. Read from the sources, so a new one is found wherever it is
 * painted. The Sandbox has the same test.
 *
 * Author Claude/bentzn
 * Generated 2026-12-23T14:36:29Z
 */
class DesignColoursTest {

    private static final Path DIR_SOURCE = Path.of("src/main/java");

    /** A string, which is kept, or a comment, which is not. */
    private static final Pattern PAT_COMMENT = Pattern.compile(
            "(\"(?:\\\\.|[^\"\\\\\\n])*\")|/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    private static final Pattern PAT_COLOUR = Pattern.compile("\\bnew (?:java\\.awt\\.)?Color\\("
            + "|\\bColor\\.decode\\(\\s*\"|\\bColor\\.[A-Z_]{3,}\\b|\\b0x[0-9A-Fa-f]{6}\\b"
            + "|\"[^\"\\n]*#[0-9A-Fa-f]{6}\\b");


    private static List<String> lstColour(String strSource) {
        List<String> lstOut = new ArrayList<>();
        Matcher matcher = PAT_COLOUR.matcher(PAT_COMMENT.matcher(strSource).replaceAll("$1"));
        while (matcher.find()) {
            lstOut.add(matcher.group());
        }
        return lstOut;
    }


    @Test
    void everyColourIsATokenOfTheDesignPackage() throws IOException {
        List<Path> lstFile;
        try (Stream<Path> stream = Files.walk(DIR_SOURCE)) {
            lstFile = stream.filter(file -> file.toString().endsWith(".java")).sorted().toList();
        }
        assertFalse(lstFile.isEmpty());
        List<String> lstFound = new ArrayList<>();
        for (Path file : lstFile) {
            for (String strColour : lstColour(Files.readString(file))) {
                lstFound.add(DIR_SOURCE.relativize(file) + ": " + strColour);
            }
        }
        assertEquals(List.of(), lstFound);
    }


    /** The control: each way a colour was written before is found, a comment is not. */
    @Test
    void aColourOfItsOwnIsFound() {
        assertEquals(5, lstColour("a = new Color(1, 2, 3); b = Color.decode(\"red\");\n"
                + "c = java.awt.Color.RED; n = 0x1A6FB4; s = \"a { color: #0d4280; }\";").size());
        assertEquals(List.of(), lstColour("/* #f2f2f2 */ c = Tokens.COL_BAD; // Color.RED\n"
                + "s = \"http://x\"; /** 0x1A6FB4 */"));
    }
}
