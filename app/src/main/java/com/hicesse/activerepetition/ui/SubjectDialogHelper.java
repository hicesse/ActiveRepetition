package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.model.Subject;

/**
 * XML-backed BottomSheetDialog for creating/editing Subjects with curated archival color swatches.
 */
public final class SubjectDialogHelper {

    private SubjectDialogHelper() {}

    public static void showSubjectDialog(
            @NonNull Context context,
            @NonNull FirestoreRepository repo,
            @Nullable Subject editing
    ) {
        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_subject, null);

        TextView txtHeading = view.findViewById(R.id.txtSheetSubjectTitle);
        TextInputLayout tilName = view.findViewById(R.id.tilSheetSubjectName);
        TextInputEditText edtName = view.findViewById(R.id.edtSheetSubjectName);
        TextInputEditText edtDesc = view.findViewById(R.id.edtSheetSubjectDesc);
        LinearLayout containerSwatches = view.findViewById(R.id.containerColorSwatches);
        MaterialButton btnSave = view.findViewById(R.id.btnSheetSaveSubject);

        txtHeading.setText(context.getString(
                editing == null ? R.string.sheet_new_subject_title : R.string.sheet_edit_subject_title));
        btnSave.setText(context.getString(
                editing == null ? R.string.sheet_subject_create_cta : R.string.sheet_subject_save_cta));

        if (editing != null) {
            if (editing.getTitle() != null) edtName.setText(editing.getTitle());
            if (editing.getDescription() != null) edtDesc.setText(editing.getDescription());
        }

        final int[] selectedIdx = new int[] { 0 };
        if (editing != null) {
            for (int i = 0; i < ColorUtils.SUBJECT_COLORS.length; i++) {
                if (ColorUtils.SUBJECT_COLORS[i].equalsIgnoreCase(editing.getColor())) {
                    selectedIdx[0] = i;
                    break;
                }
            }
        }

        float d = context.getResources().getDisplayMetrics().density;
        int inkBorder = ThemeColors.resolve(context, R.attr.arTextPrimary);
        android.graphics.Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);
        final TextView[] swatchViews = new TextView[ColorUtils.SUBJECT_COLORS.length];

        Runnable refreshSwatches = () -> {
            for (int i = 0; i < swatchViews.length; i++) {
                int color = ColorUtils.adaptAccentForTheme(context, Color.parseColor(ColorUtils.SUBJECT_COLORS[i]));
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(10 * d);
                bg.setColor(color);
                if (i == selectedIdx[0]) {
                    bg.setStroke((int) (2.5f * d), inkBorder);
                    swatchViews[i].setText("✓");
                    swatchViews[i].setTextColor(ColorUtils.contrastTextColor(color));
                    swatchViews[i].setContentDescription(context.getString(
                            R.string.sheet_subject_color_selected_cd, i + 1));
                } else {
                    bg.setStroke(0, Color.TRANSPARENT);
                    swatchViews[i].setText("");
                    swatchViews[i].setContentDescription(context.getString(
                            R.string.sheet_subject_color_cd, i + 1));
                }
                swatchViews[i].setBackground(bg);
            }
        };

        for (int row = 0; row < 2; row++) {
            LinearLayout rowLayout = new LinearLayout(context);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlLp.bottomMargin = (int) (10 * d);

            for (int col = 0; col < 4; col++) {
                final int idx = row * 4 + col;
                TextView swatch = new TextView(context);
                swatch.setGravity(Gravity.CENTER);
                swatch.setTextSize(17f);
                if (dmMedium != null) swatch.setTypeface(dmMedium);
                swatch.setContentDescription(context.getString(
                        R.string.sheet_subject_color_cd, idx + 1));
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                        0, (int) (48 * d), 1f);
                if (col < 3) sLp.rightMargin = (int) (10 * d);
                swatch.setOnClickListener(v -> {
                    selectedIdx[0] = idx;
                    refreshSwatches.run();
                });
                swatchViews[idx] = swatch;
                rowLayout.addView(swatch, sLp);
            }
            containerSwatches.addView(rowLayout, rlLp);
        }
        refreshSwatches.run();

        btnSave.setOnClickListener(v -> {
            String title = edtName.getText() != null ? edtName.getText().toString().trim() : "";
            String desc = edtDesc.getText() != null ? edtDesc.getText().toString().trim() : "";
            if (title.isEmpty()) {
                tilName.setError(context.getString(R.string.sheet_subject_name_required));
                return;
            }
            tilName.setError(null);
            String hex = ColorUtils.SUBJECT_COLORS[selectedIdx[0]];
            btnSave.setEnabled(false);

            if (editing == null) {
                repo.createSubject(title, desc, hex, new FirestoreRepository.Callback<Subject>() {
                    @Override
                    public void onSuccess(Subject data) {
                        sheet.dismiss();
                        TaskDialogHelper.showStyledFeedback(
                                context, context.getString(R.string.sheet_subject_created_feedback));
                    }

                    @Override
                    public void onError(String errorMessage) {
                        btnSave.setEnabled(true);
                        Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
            } else {
                repo.updateSubject(editing.getId(), title, desc, hex, new FirestoreRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                        sheet.dismiss();
                        TaskDialogHelper.showStyledFeedback(
                                context, context.getString(R.string.sheet_subject_updated_feedback));
                    }

                    @Override
                    public void onError(String errorMessage) {
                        btnSave.setEnabled(true);
                        Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        sheet.setContentView(view);
        TaskDialogHelper.expandBottomSheet(sheet);
        sheet.show();
    }
}
