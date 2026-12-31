package com.ecocodelabs.hydrofixum;

import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

public final class MainTabs extends OnBackPressedCallback {
    private final BottomNavigationView navigation;

    private final LinearLayout actions;
    private final View bubble;
    private final View menu;
    private final MaterialButton submit;
    private boolean reporting;
    private boolean expanded;
    private boolean typing;

    public MainTabs(View root) {
        super(false);
        actions = root.findViewById(R.id.bottomActions);
        menu = root.findViewById(R.id.expandNavigation);
        submit = root.findViewById(R.id.btnSubmitReport);
        bubble = root.findViewById(R.id.navigationBubble);
        bubble.setClipToOutline(true);
        navigation = root.findViewById(R.id.bottomNavigation);
        ViewFlipper pages = root.findViewById(R.id.tabPages);
        applyInsets(root, pages);
        menu.setOnClickListener(v -> expandReportNavigation());
        navigation.setOnItemReselectedListener(item -> {
            if (item.getItemId() == R.id.navReport) {
                expanded = false;
                updateActions(true);
            }
        });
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
            boolean wasReporting = reporting;
            reporting = id == R.id.navReport;
            expanded = false;
            if (reporting || wasReporting) updateActions(true);
            return true;
        });
    }

    void expandReportNavigation() {
        if (!reporting) return;
        expanded = true;
        updateActions(true);
    }

    boolean isReportNavigationExpanded() {
        return reporting && expanded;
    }

    private void updateActions(boolean animate) {
        if (actions.isLaidOut()) {
            TransitionManager.endTransitions(actions);
            if (animate) {
                TransitionManager.beginDelayedTransition(actions, new TransitionSet()
                        .addTransition(new ChangeBounds().addTarget(bubble).addTarget(submit)
                                .setDuration(250))
                        .addTransition(new Fade(Fade.IN).setDuration(130).setStartDelay(120)));
            }
        }
        boolean showTabs = !reporting || expanded;
        boolean sendOnly = reporting && expanded && !typing;
        bubble.setVisibility(typing ? View.GONE : View.VISIBLE);
        navigation.setVisibility(showTabs ? View.VISIBLE : View.GONE);
        menu.setVisibility(showTabs ? View.GONE : View.VISIBLE);
        submit.setVisibility(reporting ? View.VISIBLE : View.GONE);
        submit.setText(sendOnly ? null : submit.getContext().getString(R.string.btn_submit_report));
        submit.setIconResource(sendOnly ? R.drawable.ic_send : 0);
        int gap = actions.getResources().getDimensionPixelSize(R.dimen.component_gap);
        setWidth(bubble, !showTabs, 0);
        setWidth(submit, sendOnly, typing ? 0 : gap);
    }

    // One child is square and the other takes the remaining width.
    private void setWidth(View child, boolean circular, int gap) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
        params.width = circular ? actions.getLayoutParams().height : 0;
        params.weight = circular ? 0 : 1;
        params.setMarginStart(gap);
        child.setLayoutParams(params);
    }

    private void applyInsets(View root, ViewFlipper pages) {
        FrameLayout.LayoutParams layout = (FrameLayout.LayoutParams) actions.getLayoutParams();
        int bottomGap = layout.bottomMargin;
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            // Let pages draw behind the gesture handle. Only the floating bar moves up.
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            if (typing != (keyboard > bars.bottom)) {
                typing = keyboard > bars.bottom;
                updateActions(false);
            }
            view.setPadding(bars.left, bars.top, bars.right, typing ? keyboard : 0);
            layout.bottomMargin = typing ? bottomGap / 2 : bottomGap + bars.bottom;
            actions.setLayoutParams(layout);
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
