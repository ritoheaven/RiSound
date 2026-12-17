package com.risound.extension.download.local.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.system.shared.ui.RiSoundDialog;


/** The whole content of the window: fits the list to the height the dialog allows, below the parts that stay in view. */
public final class PickerContent extends LinearLayout {
    public CappedScroll scroll;

    public PickerContent(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        if (scroll != null) {
            int fixed = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child == scroll || child.getVisibility() == GONE) continue;
                measureChild(child, widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                fixed += child.getMeasuredHeight();
            }
            int room = RiSoundDialog.bodyMaxHeight(getContext()) - fixed;
            scroll.limit = Math.max(Dimens.dp(getContext(), 120), room);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
