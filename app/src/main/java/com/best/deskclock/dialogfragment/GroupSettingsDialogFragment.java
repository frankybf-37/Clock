// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.dialogfragment;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.IntentCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.best.deskclock.R;
import com.best.deskclock.data.Weekdays;
import com.best.deskclock.databinding.DialogGroupSettingsBinding;
import com.best.deskclock.provider.Alarm;
import com.best.deskclock.ringtone.RingtonePickerActivity;
import com.best.deskclock.utils.Utils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Locale;

/**
 * Dialog that applies a single action to every alarm of an alarm group (category): turn all on,
 * turn all off, delete all, or set the repeat days and the ringtone for all of them.
 */
public class GroupSettingsDialogFragment extends DialogFragment {

    public static final String TAG = "group_settings_dialog";
    public static final String REQUEST_KEY = "group_settings_request_key";
    public static final String RESULT_CATEGORY_ID = "result_group_category_id";
    public static final String RESULT_ACTION = "result_group_action";
    public static final String RESULT_DAYS_CHANGED = "result_group_days_changed";
    public static final String RESULT_DAYS = "result_group_days";
    public static final String RESULT_SOUND_URI = "result_group_sound_uri";

    public static final int ACTION_ENABLE_ALL = 1;
    public static final int ACTION_DISABLE_ALL = 2;
    public static final int ACTION_DELETE_ALL = 3;
    public static final int ACTION_APPLY = 4;

    private static final String ARG_CATEGORY_ID = "arg_group_category_id";
    private static final String ARG_CATEGORY_NAME = "arg_group_category_name";
    private static final String STATE_DAYS = "state_group_days";
    private static final String STATE_DAYS_CHANGED = "state_group_days_changed";
    private static final String STATE_SOUND_URI = "state_group_sound_uri";

    /** Calendar day constants in the order the day buttons are shown (Sunday first). */
    private static final int[] CALENDAR_DAYS = {
        Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
    };

    private DialogGroupSettingsBinding mBinding;
    private int mDays;
    private boolean mDaysChanged;
    private String mSoundUri;

    private final ActivityResultLauncher<Intent> mRingtonePickerLauncher = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                return;
            }
            final Uri uri = IntentCompat.getParcelableExtra(
                result.getData(), RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.class);
            if (uri != null) {
                mSoundUri = uri.toString();
            }
        });

    public static GroupSettingsDialogFragment newInstance(long categoryId, @NonNull String categoryName) {
        final Bundle args = new Bundle();
        args.putLong(ARG_CATEGORY_ID, categoryId);
        args.putString(ARG_CATEGORY_NAME, categoryName);
        final GroupSettingsDialogFragment fragment = new GroupSettingsDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static void show(@NonNull FragmentManager manager, @NonNull GroupSettingsDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_DAYS, computeSelectedDays());
        outState.putBoolean(STATE_DAYS_CHANGED, mDaysChanged);
        outState.putString(STATE_SOUND_URI, mSoundUri);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        final String categoryName = requireArguments().getString(ARG_CATEGORY_NAME, "");

        if (savedInstanceState != null) {
            mDays = savedInstanceState.getInt(STATE_DAYS, 0);
            mDaysChanged = savedInstanceState.getBoolean(STATE_DAYS_CHANGED, false);
            mSoundUri = savedInstanceState.getString(STATE_SOUND_URI);
        }

        mBinding = DialogGroupSettingsBinding.inflate(getLayoutInflater());
        setupDayButtons();
        setupActionButtons();

        return new MaterialAlertDialogBuilder(requireContext())
            .setTitle(categoryName)
            .setView(mBinding.getRoot())
            .setPositiveButton(R.string.group_settings_apply, (dialog, which) -> postResult(ACTION_APPLY))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    private void setupDayButtons() {
        final String[] shortNames = DateFormatSymbols.getInstance(Locale.getDefault()).getShortWeekdays();
        final Weekdays selected = Weekdays.fromBits(mDays);

        for (int calendarDay : CALENDAR_DAYS) {
            final MaterialButton button = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
            button.setId(View.generateViewId());
            button.setTag(calendarDay);
            button.setText(shortNames[calendarDay]);
            button.setCheckable(true);
            button.setInsetLeft(0);
            button.setInsetRight(0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setPadding(0, 0, 0, 0);
            button.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mBinding.groupDaysToggle.addView(button);
            if (selected.isBitOn(calendarDay)) {
                mBinding.groupDaysToggle.check(button.getId());
            }
        }

        // Listen only after the initial selection is applied, so opening the dialog is not a change.
        mBinding.groupDaysToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> mDaysChanged = true);
    }

    private void setupActionButtons() {
        mBinding.groupEnableAllButton.setOnClickListener(v -> finishWith(ACTION_ENABLE_ALL));
        mBinding.groupDisableAllButton.setOnClickListener(v -> finishWith(ACTION_DISABLE_ALL));
        mBinding.groupSoundButton.setOnClickListener(v -> mRingtonePickerLauncher.launch(
            RingtonePickerActivity.createAlarmRingtonePickerIntent(requireContext(), new Alarm())));
        mBinding.groupDeleteAllButton.setOnClickListener(v -> confirmDeleteAll());
    }

    private void confirmDeleteAll() {
        new MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.group_settings_delete_confirm)
            .setPositiveButton(R.string.group_settings_delete_all, (dialog, which) -> finishWith(ACTION_DELETE_ALL))
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void finishWith(int action) {
        postResult(action);
        dismiss();
    }

    /** Returns the bit mask of the day buttons currently checked. */
    private int computeSelectedDays() {
        if (mBinding == null) {
            return mDays;
        }
        Weekdays weekdays = Weekdays.NONE;
        for (int i = 0; i < mBinding.groupDaysToggle.getChildCount(); i++) {
            final View child = mBinding.groupDaysToggle.getChildAt(i);
            if (child instanceof MaterialButton && ((MaterialButton) child).isChecked()) {
                weekdays = weekdays.setBit((Integer) child.getTag(), true);
            }
        }
        return weekdays.getBits();
    }

    private void postResult(int action) {
        final Bundle result = new Bundle();
        result.putLong(RESULT_CATEGORY_ID, requireArguments().getLong(ARG_CATEGORY_ID, Alarm.DEFAULT_CATEGORY_ID));
        result.putInt(RESULT_ACTION, action);
        result.putBoolean(RESULT_DAYS_CHANGED, mDaysChanged);
        result.putInt(RESULT_DAYS, computeSelectedDays());
        result.putString(RESULT_SOUND_URI, mSoundUri);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
    }
}
