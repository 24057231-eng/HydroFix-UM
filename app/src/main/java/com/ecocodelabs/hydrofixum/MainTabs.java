package com.ecocodelabs.hydrofixum;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;

final class MainTabs extends OnBackPressedCallback {
    private final BottomNavigationView navigation;

    MainTabs(View root) {
        super(false);
        View bubble = root.findViewById(R.id.navigationBubble);
        bubble.setClipToOutline(true);
        navigation = root.findViewById(R.id.bottomNavigation);
        ViewFlipper pages = root.findViewById(R.id.tabPages);
        applyInsets(root, bubble, pages);
        navigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            int page;
            if (id == R.id.navTickets) page = R.id.ticketsPage;
            else if (id == R.id.navReport) page = R.id.reportPage;
            else if (id == R.id.navImpact) page = R.id.impactPage;
            else if (id == R.id.navProfile) page = R.id.profilePage;
            else return false;

            pages.setDisplayedChild(pages.indexOfChild(pages.findViewById(page)));
            setEnabled(id != R.id.navTickets);
            return true;
        });
    }

    private static void applyInsets(View root, View bubble, ViewFlipper pages) {
        FrameLayout.LayoutParams layout = (FrameLayout.LayoutParams) bubble.getLayoutParams();
        int bottomGap = layout.bottomMargin;
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            // Let pages draw behind the gesture handle. Only the floating bar moves up.
            view.setPadding(bars.left, bars.top, bars.right, 0);
            layout.bottomMargin = bottomGap + bars.bottom;
            bubble.setLayoutParams(layout);
            for (int i = 0; i < pages.getChildCount(); i++) {
                View page = pages.getChildAt(i);
                page.setPadding(page.getPaddingLeft(), page.getPaddingTop(),
                        page.getPaddingRight(), layout.height + layout.bottomMargin);
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }

    void select(@IdRes int id) {
        navigation.setSelectedItemId(id);
    }

    @IdRes int selectedId() {
        return navigation.getSelectedItemId();
    }

    @Override
    public void handleOnBackPressed() {
        select(R.id.navTickets);
    }
}
