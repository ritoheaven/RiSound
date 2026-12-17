package com.risound.extension.ui.settings.framework;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;
import com.risound.extension.ui.settings.transfer.SettingsTransferRows;

/** The icons of the two rows of the settings backup ({@link SettingsTransferRows}). */
public class TransferIconsTest {
    @Test
    public void exportUsesTheUploadArrowThenTheShareIcon() {
        assertArrayEquals(new String[]{"risound_set_export", "ic_actions_upload", "ic_actions_share"}, SettingsIcons.candidates("export"));
    }

    @Test
    public void importUsesSoundCloudsImportIcon() {
        assertArrayEquals(new String[]{"risound_set_import", "ic_actions_import"}, SettingsIcons.candidates("import"));
    }
}
