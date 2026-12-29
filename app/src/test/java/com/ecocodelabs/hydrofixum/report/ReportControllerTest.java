package com.ecocodelabs.hydrofixum.report;

import com.ecocodelabs.hydrofixum.R;

import org.junit.Test;

import static com.ecocodelabs.hydrofixum.report.ReportController.validationError;
import static org.junit.Assert.assertEquals;

public class ReportControllerTest {
    @Test
    public void requiresPhotoThenEachDropdownInFormOrder() {
        assertEquals(R.string.report_photo_required, validationError(false, 0, 0, 0));
        assertEquals(R.string.report_location_required, validationError(true, 0, 0, 0));
        assertEquals(R.string.report_floor_required, validationError(true, 1, 0, 0));
        assertEquals(R.string.report_facility_required, validationError(true, 1, 1, 0));
        assertEquals(0, validationError(true, 1, 1, 1));
    }
}
