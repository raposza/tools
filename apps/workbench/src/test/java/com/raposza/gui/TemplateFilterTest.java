// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.api.model.DataId;

import org.junit.jupiter.api.Test;

import java.util.List;

import javax.swing.tree.DefaultMutableTreeNode;

/**
 * Author Claude/bentzn
 * Generated 2026-12-18T10:00:00Z
 */
class TemplateFilterTest {

    private static final DataId ID_RULES = new DataId("pkg", "Splice.AmuletRules", "AmuletRules");

    private static final DataId ID_DEAL = new DataId("pkg", "Demo.Deal", "Deal");


    private static boolean isHidden(String strPattern, DataId id) {
        return new TemplateFilter(List.of(strPattern)).isHidden(id);
    }


    private static String labelAt(DefaultMutableTreeNode root, int idxSection) {
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) root.getChildAt(idxSection);
        return ((NavItem) node.getUserObject()).label();
    }


    @Test
    void aStarStandsForAnything() {
        assertTrue(isHidden("Splice*", ID_RULES));
        assertTrue(isHidden("splice*", ID_RULES));
        assertTrue(isHidden("*:AmuletRules", ID_RULES));
        assertTrue(isHidden("*Amulet*", ID_RULES));
        assertFalse(isHidden("Splice*", ID_DEAL));
    }


    @Test
    void withoutAStarTheWholeNameIsMeant() {
        assertTrue(isHidden("Demo.Deal:Deal", ID_DEAL));
        assertFalse(isHidden("Demo", ID_DEAL));
        // A DOT IS A DOT: the name is text and not an expression.
        assertFalse(isHidden("Demo.Deal:Deal", new DataId("pkg", "DemoXDeal", "Deal")));
    }


    @Test
    void severalAreTypedWithCommasOrBlanks() {
        assertEquals(List.of("Splice*", "DA.*"), TemplateFilter.lstOf(" Splice*, DA.*  Splice* "));
        assertEquals(List.of(), TemplateFilter.lstOf("  "));
    }


    @Test
    void theTreeLeavesThemOutAndSaysHowMany() {
        FakeNavClient client = new FakeNavClient().withParty("alice::abc", "Alice")
                .withContract("00aa", "pkg1", "Account", "owner")
                .withContract("00bb", "pkg1", "Account", "owner")
                .withContract("00cc", "pkg1", "Iou", "issuer");
        LedgerSnapshot snap = LedgerSnapshot.load(client, List.of("alice::abc"), 500);

        DefaultMutableTreeNode root = NavigatorPanel.buildRoot(snap, "",
                new TemplateFilter(List.of("*:Account")));

        assertEquals("Templates seen (1, 1 hidden)", labelAt(root, 2));
        assertEquals("Contracts (1, 2 hidden)", labelAt(root, 3));
        assertEquals("Contracts (3)", labelAt(NavigatorPanel.buildRoot(snap, ""), 3));
    }


    @Test
    void theNameColumnIsAsWideAsTheLongestNameShown() {
        FakeNavClient client = new FakeNavClient().withParty("alice::abc", "Alice")
                .withContract("00aa", "pkg1", "AVeryLongTemplateNameThatIsCutOff", "owner")
                .withContract("00bb", "pkg1", "Iou", "issuer");
        LedgerSnapshot snap = LedgerSnapshot.load(client, List.of("alice::abc"), 500);

        int cntName = NavigatorPanel.strTemplateOf(snap.lstContract().get(0)).length();
        assertTrue(cntName > NavItem.CNT_TEMPLATE_COL);
        assertEquals(cntName, NavigatorPanel.cntColOf(snap.lstContract()));
        assertEquals(NavItem.CNT_TEMPLATE_COL,
                NavigatorPanel.cntColOf(snap.lstContract().subList(1, 2)));
    }
}
