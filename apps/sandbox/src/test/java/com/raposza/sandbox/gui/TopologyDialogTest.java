// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.sandbox.app.DiscoveryDoc;

import com.raposza.labnet.LocalNetPorts;
import com.raposza.labnet.SetupDescription;
import com.raposza.sandbox.app.SetupDoc;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Path;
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
import org.junit.jupiter.api.io.TempDir;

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
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_LOCALNET, TopologyDialog.strTopologyOf("LabNet"));
        // OK IS THE EXPANDED WINDOW'S ANSWER, and it starts the topology the
        // panel is about - his instruction of 2026-11-17.
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_LOCALNET, TopologyDialog.strTopologyOf("OK"));
        // AND A DESCRIPTION FILE IS A LABNET'S.
        assertEquals(DiscoveryDoc.STR_TOPOLOGY_LOCALNET,
                TopologyDialog.strTopologyOf("Open description..."));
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


    /**
     * THE FILE'S PARTICIPANTS ARE THE WINDOW'S, a position left out included,
     * and a name this window cannot run is refused before the window opens.
     */
    @Test
    void aDescriptionBringsItsParticipants(@TempDir Path dirTmp) throws IOException {
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.seedUnits(List.of(
                new SetupDoc.UnitSeed("seller", 1, false, List.of(), List.of()),
                new SetupDoc.UnitSeed("intermediary", 3, false, List.of(), List.of())));
        SetupDescription setup = doc.write(dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX));

        assertEquals(List.of("sv", "seller", "", "intermediary"), setup.lstRole());
        assertNull(TopologyDialog.strSetupRefusalOf(setup));

        doc.seedUnits(List.of(new SetupDoc.UnitSeed("s".repeat(21), 1, false, List.of(),
                List.of())));
        assertNotNull(TopologyDialog.strSetupRefusalOf(
                doc.write(dirTmp.resolve("long" + SetupDoc.STR_SUFFIX))));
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
            assertEquals(4, pane.getOptions().length);
            assertEquals("Open description...", ((JButton) pane.getOptions()[3]).getText());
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
