// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.sandbox.app.DiscoveryDoc;

import com.raposza.runtime.localnet.LocalNetPorts;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The topology question is an APPLICATION WINDOW - his report of 2026-10-04,
 * "This dialog is not an app window. Does not show up in the panel below."
 *
 * Author Claude/bentzn
 */
class TopologyDialogTest {

    /** Both answers map to the discovery document's words; anything else is a refusal. */
    @Test
    void answersMapToTheDiscoveryWords() {
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_SANDBOX, TopologyDialog.strTopologyOf("Single participant"));
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_LOCALNET, TopologyDialog.strTopologyOf("LocalNetND"));
        // OK IS THE EXPANDED WINDOW'S ANSWER, and it starts the topology the
        // panel is about - his instruction of 2026-11-17.
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_LOCALNET, TopologyDialog.strTopologyOf("OK"));
        assertNull(TopologyDialog.strTopologyOf("Cancel"));
        assertNull(TopologyDialog.strTopologyOf(null));
        assertNull(TopologyDialog.strTopologyOf(JOptionPane.UNINITIALIZED_VALUE));
    }


    /** The stock three, in the order their ports are numbered. */
    @Test
    void theStockThreeAreTheDefault() {
        assertEquals(List.of("sv", "app-provider", "app-user"), TopologyDialog.LST_ROLE_DEFAULT);
    }


    /**
     * A NAME BECOMES A CONF KEY, A DATABASE AND A PORT LABEL, so the rule is
     * the strictest of the three and the refusal says which rule was broken.
     */
    @Test
    void aNameIsRefusedWithAReason() {
        List<String> lstRole = new ArrayList<>(TopologyDialog.LST_ROLE_DEFAULT);

        assertNull(TopologyDialog.strRefusalOf("bank-a", lstRole));
        assertNull(TopologyDialog.strRefusalOf("b2", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf(null, lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("  ", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("2bank", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("Bank", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("bank a", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("bank_a", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("-bank", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("b".repeat(21), lstRole));
        // ALREADY THERE, whichever of the three it is.
        assertNotNull(TopologyDialog.strRefusalOf("sv", lstRole));
        assertNotNull(TopologyDialog.strRefusalOf("app-user", lstRole));

        // THE BLOCK IS WHAT CAPS IT - LocalNetPorts.N_ROLE_MAX.
        while (lstRole.size() < LocalNetPorts.N_ROLE_MAX) {
            lstRole.add("org-" + lstRole.size());
        }
        assertNotNull(TopologyDialog.strRefusalOf("one-too-many", lstRole));
    }


    /** THE SV STAYS - his answer 3 of 2026-11-17, "for coins and such". */
    @Test
    void theSvCannotBeRemovedAndNeitherCanNothing() {
        assertNotNull(TopologyDialog.strRemovalRefusalOf("sv"));
        assertNotNull(TopologyDialog.strRemovalRefusalOf(null));
        assertNull(TopologyDialog.strRemovalRefusalOf("app-user"));
        assertNull(TopologyDialog.strRemovalRefusalOf("bank-a"));
    }


    /**
     * ADVANCED EXPANDS AND ANSWERS NOTHING - his instruction of 2026-11-17.
     * The participants are in the pane before it is clicked, so the list the
     * caller reads is never empty; what the click changes is whether the
     * operator can see them.
     */
    @Test
    void advancedShowsTheParticipantsAndSetsNoValue() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "no display");
        AtomicReference<JFrame> refFrame = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> refFrame.set(TopologyDialog.frmBuild(null)));
        JFrame frm = refFrame.get();
        try {
            TopologyDialog.PaneTopology pane = TopologyDialog.paneOf(frm);
            assertEquals(TopologyDialog.LST_ROLE_DEFAULT, pane.lstRole());
            JPanel pnlMessage = (JPanel) pane.getMessage();
            JPanel pnlRoles = (JPanel) pnlMessage.getComponent(pnlMessage.getComponentCount() - 1);
            assertFalse(pnlRoles.isVisible());

            JButton btnAdvanced = (JButton) pane.getOptions()[2];
            assertEquals("Advanced", btnAdvanced.getText());
            SwingUtilities.invokeAndWait(btnAdvanced::doClick);

            assertTrue(pnlRoles.isVisible());
            // THE ROW IS OK AND CANCEL WHILE IT IS OPEN - his instruction of
            // 2026-11-17.
            assertEquals(2, pane.getOptions().length);
            assertEquals("OK", ((JButton) pane.getOptions()[0]).getText());
            assertEquals("Cancel", ((JButton) pane.getOptions()[1]).getText());
            // IT IS NOT AN ANSWER: the pane still holds no value, so the
            // secondary loop in `choose` is still running.
            assertEquals(JOptionPane.UNINITIALIZED_VALUE, pane.getValue());

            // CANCEL PUTS THE FIRST QUESTION BACK, with the list as it was.
            JButton btnCancel = (JButton) pane.getOptions()[1];
            SwingUtilities.invokeAndWait(btnCancel::doClick);

            assertFalse(pnlRoles.isVisible());
            assertEquals(3, pane.getOptions().length);
            assertEquals(TopologyDialog.LST_ROLE_DEFAULT, pane.lstRole());
            assertEquals(JOptionPane.UNINITIALIZED_VALUE, pane.getValue());
        }
        finally {
            SwingUtilities.invokeAndWait(frm::dispose);
        }
    }


    /**
     * A FRAME WITH NO OWNER is what the panel lists. The dialog it replaces was
     * owned by Swing's hidden shared frame and so marked transient for it.
     */
    @Test
    void theQuestionIsAnOwnerlessNormalFrame() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "no display");
        AtomicReference<JFrame> refFrame = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> refFrame.set(TopologyDialog.frmBuild(null)));
        JFrame frm = refFrame.get();
        try {
            assertNull(frm.getOwner());
            assertEquals(Window.Type.NORMAL, frm.getType());
            assertEquals("Raposza Sandbox", frm.getTitle());
            assertEquals(JFrame.DO_NOTHING_ON_CLOSE, frm.getDefaultCloseOperation());
        }
        finally {
            SwingUtilities.invokeAndWait(frm::dispose);
        }
    }

}
