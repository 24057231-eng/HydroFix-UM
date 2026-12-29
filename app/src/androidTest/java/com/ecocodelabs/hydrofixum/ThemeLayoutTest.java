package com.ecocodelabs.hydrofixum;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.ViewFlipper;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class ThemeLayoutTest {
    @Test
    public void tabsNavigateAndFitLongAccountDetailsInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(this::checkHomeLayouts);
    }

    private void checkHomeLayouts() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
            Configuration config = new Configuration(app.getResources().getConfiguration());
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | mode;
            config.fontScale = 1.5f;
            Context context = new ContextThemeWrapper(app.createConfigurationContext(config),
                    R.style.Theme_HydroFixUM);
            View home = LayoutInflater.from(context).inflate(R.layout.activity_main, null);
            MainTabs tabs = new MainTabs(home);
            ViewFlipper pages = home.findViewById(R.id.tabPages);
            assertEquals(R.id.ticketsPage, pages.getCurrentView().getId());
            tabs.select(R.id.navReport);
            assertEquals(R.id.reportPage, pages.getCurrentView().getId());
            tabs.select(R.id.navImpact);
            assertEquals(R.id.impactPage, pages.getCurrentView().getId());
            assertTrue(tabs.isEnabled());
            tabs.handleOnBackPressed();
            assertEquals(R.id.navTickets, tabs.selectedId());
            assertFalse(tabs.isEnabled());
            tabs.select(R.id.navProfile);
            assertEquals(R.id.profilePage, pages.getCurrentView().getId());
            TextView welcome = home.findViewById(R.id.welcome);
            TextView email = home.findViewById(R.id.email);
            TextView role = home.findViewById(R.id.role);
            welcome.setText(context.getString(R.string.auth_welcome, "A long name for a UM account"));
            email.setText("long.student.address@siswa.um.edu.my");
            role.setText(R.string.auth_admin);

            float density = context.getResources().getDisplayMetrics().density;
            int width = Math.round(320 * density);
            int height = Math.round(560 * density);
            home.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            home.layout(0, 0, width, height);
            assertEquals(context.getColor(R.color.text_primary), welcome.getCurrentTextColor());
            assertTrue(email.getLineCount() > 1);
            View bar = home.findViewById(R.id.bottomNavigation);
            assertTrue(pages.getCurrentView().getPaddingBottom() >= bar.getHeight());
            for (int id : new int[]{R.id.btnLogout, R.id.navTickets, R.id.navReport, R.id.navImpact, R.id.navProfile}) {
                assertTrue(home.findViewById(id).getHeight() >= Math.round(48 * density));
            }
        }
    }
}
