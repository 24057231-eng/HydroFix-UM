package com.ecocodelabs.hydrofixum;

import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class AboutDialog extends DialogFragment {
    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Context context = requireContext();
        View content = requireActivity().getLayoutInflater().inflate(R.layout.dialog_about, null);
        TextView version = content.findViewById(R.id.aboutVersion);
        try {
            String name = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            version.setText(getString(R.string.about_version, name));
        } catch (PackageManager.NameNotFoundException e) {
            version.setVisibility(View.GONE);
        }
        return new MaterialAlertDialogBuilder(context)
                .setView(content)
                .setPositiveButton(R.string.close, null)
                .create();
    }
}
