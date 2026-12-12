package com.goldmanyo.sibo;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.LayoutInflater;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 골드만요 시보 메인 화면.
 */
public class MainActivity extends Activity {

    private static final String TAG = "SiboMain";
    private static final int REQ_NOTIFICATIONS = 501;

    private Switch swEnable;
    private Switch swNight;
    private TextView tvStatus;
    private TextView tvNext;
    private TextView tvPermAlarm;
    private TextView tvPermNotif;
    private TextView tvPermBattery;
    private CheckBox cbHour;
    private CheckBox cbHalf;
    private RadioGroup rgMode;
    private RadioButton rbBoth;
    private RadioButton rbVoice;
    private RadioButton rbTone;
    private RadioButton rbVibrate;
    private LinearLayout llVibrate;
    private SeekBar sbVibrate;
    private TextView tvVibrateSec;
    private Button btnNightStart;
    private Button btnNightEnd;
    private Button btnTest;

    private LinearLayout llAlarmList;
    private TextView tvAlarmEmpty;
    private TextView tvAlarmNext;
    private LinearLayout llRinging;
    private TextView tvRinging;

    private boolean binding;
    private boolean lastRinging;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateStatus();
            handler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        swEnable = findViewById(R.id.sw_enable);
        swNight = findViewById(R.id.sw_night);
        tvStatus = findViewById(R.id.tv_status);
        tvNext = findViewById(R.id.tv_next);
        tvPermAlarm = findViewById(R.id.tv_perm_alarm);
        tvPermNotif = findViewById(R.id.tv_perm_notif);
        tvPermBattery = findViewById(R.id.tv_perm_battery);
        cbHour = findViewById(R.id.cb_hour);
        cbHalf = findViewById(R.id.cb_half);
        rgMode = findViewById(R.id.rg_mode);
        rbBoth = findViewById(R.id.rb_both);
        rbVoice = findViewById(R.id.rb_voice);
        rbTone = findViewById(R.id.rb_tone);
        rbVibrate = findViewById(R.id.rb_vibrate);
        llVibrate = findViewById(R.id.ll_vibrate);
        sbVibrate = findViewById(R.id.sb_vibrate);
        tvVibrateSec = findViewById(R.id.tv_vibrate_sec);
        btnNightStart = findViewById(R.id.btn_night_start);
        btnNightEnd = findViewById(R.id.btn_night_end);
        btnTest = findViewById(R.id.btn_test);

        llAlarmList = findViewById(R.id.ll_alarm_list);
        tvAlarmEmpty = findViewById(R.id.tv_alarm_empty);
        tvAlarmNext = findViewById(R.id.tv_alarm_next);
        llRinging = findViewById(R.id.ll_ringing);
        tvRinging = findViewById(R.id.tv_ringing);

        SiboNotification.ensureChannel(this);
        loadSettings();
        wireListeners();
    }

    private void loadSettings() {
        binding = true;
        swEnable.setChecked(Prefs.enabled(this));
        cbHour.setChecked(Prefs.onHour(this));
        cbHalf.setChecked(Prefs.onHalf(this));

        int mode = Prefs.mode(this);
        if (mode == Prefs.MODE_VOICE) {
            rbVoice.setChecked(true);
        } else if (mode == Prefs.MODE_TONE) {
            rbTone.setChecked(true);
        } else if (mode == Prefs.MODE_VIBRATE) {
            rbVibrate.setChecked(true);
        } else {
            rbBoth.setChecked(true);
        }

        int vibrateSec = Prefs.vibrateSeconds(this);
        sbVibrate.setProgress(vibrateSec - SiboVibrate.MIN_SECONDS);
        tvVibrateSec.setText(SiboVibrate.text(vibrateSec));
        llVibrate.setVisibility(mode == Prefs.MODE_VIBRATE ? View.VISIBLE : View.GONE);

        swNight.setChecked(Prefs.nightEnabled(this));
        btnNightStart.setText(SiboTime.hhmm(Prefs.nightStart(this)));
        btnNightEnd.setText(SiboTime.hhmm(Prefs.nightEnd(this)));
        btnNightStart.setEnabled(Prefs.nightEnabled(this));
        btnNightEnd.setEnabled(Prefs.nightEnabled(this));
        binding = false;
    }

    private void wireListeners() {
        swEnable.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.setEnabled(this, isChecked);
            if (isChecked) {
                long next = AlarmScheduler.schedule(this);
                if (next <= 0) {
                    toast("울릴 시각이 없습니다. 정시나 30분을 골라 주세요.");
                }
                if (!AlarmScheduler.canScheduleExact(this)) {
                    toast("정확한 알람 권한을 허용하면 정시에 더 정확히 울립니다.");
                }
                requestNotificationPermissionIfNeeded();
            } else {
                AlarmScheduler.cancel(this);
                toast("시보를 껐습니다.");
            }
            updateStatus();
        });

        cbHour.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.setOnHour(this, isChecked);
            reschedule();
        });

        cbHalf.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.setOnHalf(this, isChecked);
            reschedule();
        });

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            if (binding) {
                return;
            }
            if (checkedId == R.id.rb_voice) {
                Prefs.setMode(this, Prefs.MODE_VOICE);
            } else if (checkedId == R.id.rb_tone) {
                Prefs.setMode(this, Prefs.MODE_TONE);
            } else if (checkedId == R.id.rb_vibrate) {
                Prefs.setMode(this, Prefs.MODE_VIBRATE);
            } else {
                Prefs.setMode(this, Prefs.MODE_BOTH);
            }
            llVibrate.setVisibility(checkedId == R.id.rb_vibrate ? View.VISIBLE : View.GONE);
            updateStatus();
        });

        sbVibrate.setMax(SiboVibrate.MAX_SECONDS - SiboVibrate.MIN_SECONDS);
        sbVibrate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int seconds = SiboVibrate.clamp(progress + SiboVibrate.MIN_SECONDS);
                tvVibrateSec.setText(SiboVibrate.text(seconds));
                if (fromUser && !binding) {
                    Prefs.setVibrateSeconds(MainActivity.this, seconds);
                    updateStatus();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        bindVibratePreset(R.id.btn_v3, 3);
        bindVibratePreset(R.id.btn_v5, 5);
        bindVibratePreset(R.id.btn_v10, 10);
        bindVibratePreset(R.id.btn_v30, 30);
        bindVibratePreset(R.id.btn_v60, 60);

        swNight.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.setNightEnabled(this, isChecked);
            btnNightStart.setEnabled(isChecked);
            btnNightEnd.setEnabled(isChecked);
            reschedule();
        });

        btnNightStart.setOnClickListener(v -> pickTime(true));
        btnNightEnd.setOnClickListener(v -> pickTime(false));

        btnTest.setOnClickListener(v -> runTest());

        findViewById(R.id.btn_alarm_add).setOnClickListener(v -> openAlarmEditor(0));
        findViewById(R.id.btn_stop_ring).setOnClickListener(v -> stopRinging());

        findViewById(R.id.btn_perm_alarm).setOnClickListener(v -> openExactAlarmSettings());
        findViewById(R.id.btn_perm_notif).setOnClickListener(v -> openNotificationPermission());
        findViewById(R.id.btn_perm_battery).setOnClickListener(v -> openBatterySettings());
    }

    private void reschedule() {
        if (Prefs.enabled(this)) {
            AlarmScheduler.schedule(this);
        }
        updateStatus();
    }

    private void pickTime(final boolean start) {
        int current = start ? Prefs.nightStart(this) : Prefs.nightEnd(this);
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        int value = hourOfDay * 60 + minute;
                        if (start) {
                            Prefs.setNightStart(MainActivity.this, value);
                            btnNightStart.setText(SiboTime.hhmm(value));
                        } else {
                            Prefs.setNightEnd(MainActivity.this, value);
                            btnNightEnd.setText(SiboTime.hhmm(value));
                        }
                        reschedule();
                    }
                },
                current / 60,
                current % 60,
                true);
        dialog.show();
    }

    private void runTest() {
        Intent service = new Intent(this, SiboService.class);
        service.setAction(SiboService.ACTION_ANNOUNCE);
        service.putExtra(SiboService.EXTRA_AT, System.currentTimeMillis());
        try {
            startForegroundService(service);
            if (Prefs.mode(this) == Prefs.MODE_VIBRATE) {
                toast(SiboVibrate.text(Prefs.vibrateSeconds(this)) + " 동안 진동으로 알려 드립니다.");
            } else {
                toast("시보음을 들려 드립니다.");
            }
        } catch (Throwable t) {
            Log.w(TAG, "test failed", t);
            toast("테스트 재생을 시작하지 못했습니다.");
        }
    }

    private void bindVibratePreset(int viewId, final int seconds) {
        Button button = findViewById(viewId);
        button.setOnClickListener(v -> {
            int s = SiboVibrate.clamp(seconds);
            sbVibrate.setProgress(s - SiboVibrate.MIN_SECONDS);
            tvVibrateSec.setText(SiboVibrate.text(s));
            Prefs.setVibrateSeconds(MainActivity.this, s);
            updateStatus();
        });
    }

    /** 지금 고른 소리 방식을 짧게 적는다. */
    private String modeText() {
        int mode = Prefs.mode(this);
        if (mode == Prefs.MODE_VOICE) {
            return "음성만";
        }
        if (mode == Prefs.MODE_TONE) {
            return "시보음만";
        }
        if (mode == Prefs.MODE_VIBRATE) {
            return "진동만 " + SiboVibrate.text(Prefs.vibrateSeconds(this));
        }
        return "시보음+음성";
    }

    // ---- 지정 알람 목록 ----

    private void openAlarmEditor(int alarmId) {
        Intent intent = new Intent(this, AlarmEditActivity.class);
        intent.putExtra(AlarmEditActivity.EXTRA_ID, alarmId);
        try {
            startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "open editor failed", t);
            toast("알람 편집 화면을 열지 못했습니다.");
        }
    }

    private void refreshAlarms() {
        List<AlarmItem> items = AlarmStore.all(this);
        llAlarmList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        long now = System.currentTimeMillis();
        long nearest = Long.MAX_VALUE;

        for (final AlarmItem item : items) {
            View row = inflater.inflate(R.layout.row_alarm, llAlarmList, false);
            TextView tvTime = row.findViewById(R.id.tv_row_time);
            TextView tvSummary = row.findViewById(R.id.tv_row_summary);
            TextView tvText = row.findViewById(R.id.tv_row_text);
            Switch sw = row.findViewById(R.id.sw_row);

            tvTime.setText(item.timeText());
            tvTime.setTextColor(getColor(item.enabled ? R.color.text_main : R.color.text_sub));
            tvSummary.setText(item.summary());
            // 진동만 알람은 목록에서 한눈에 구분되도록 색을 달리한다.
            tvSummary.setTextColor(getColor(item.isVibrateOnly() ? R.color.amber : R.color.text_sub));
            if (item.text != null && !item.text.trim().isEmpty()) {
                tvText.setVisibility(View.VISIBLE);
                tvText.setText("\u201C" + item.text.trim() + "\u201D");
            } else {
                tvText.setVisibility(View.GONE);
            }

            sw.setChecked(item.enabled);
            sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
                AlarmStore.setEnabled(MainActivity.this, item.id, isChecked);
                AlarmItem saved = AlarmStore.find(MainActivity.this, item.id);
                if (saved != null) {
                    if (isChecked) {
                        long next = CustomAlarmScheduler.schedule(MainActivity.this, saved);
                        toast(next > 0L
                                ? "알람을 켰습니다. 다음은 " + SiboTime.clockText(next) + "입니다."
                                : "울릴 시각을 계산하지 못했습니다.");
                    } else {
                        CustomAlarmScheduler.cancel(MainActivity.this, saved.id);
                        toast("알람을 껐습니다.");
                    }
                }
                refreshAlarms();
            });

            row.setOnClickListener(v -> openAlarmEditor(item.id));
            llAlarmList.addView(row);

            if (item.enabled) {
                long next = AlarmTimeCalc.nextTrigger(
                        now, item.hour, item.minute, item.repeatType, item.daysMask,
                        java.util.TimeZone.getDefault());
                if (next > 0L && next < nearest) {
                    nearest = next;
                }
            }
        }

        tvAlarmEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (nearest != Long.MAX_VALUE) {
            tvAlarmNext.setText("다음 " + SiboTime.clockText(nearest) + " · "
                    + SiboTime.remainingText(nearest));
        } else {
            tvAlarmNext.setText(items.isEmpty() ? "" : "켜 둔 알람 없음");
        }
    }

    private void updateRinging() {
        boolean ringing = CustomAlarmService.ringing;
        if (lastRinging && !ringing) {
            // 울림이 끝나면 1회성 알람이 꺼진 것 등을 목록에 반영한다.
            refreshAlarms();
        }
        lastRinging = ringing;
        llRinging.setVisibility(ringing ? View.VISIBLE : View.GONE);
        if (ringing) {
            String text = CustomAlarmService.ringingText;
            tvRinging.setText(text == null || text.isEmpty()
                    ? "지정 알람이 울리고 있습니다"
                    : "울리는 중 · " + text);
        }
    }

    private void stopRinging() {
        try {
            stopService(new Intent(this, CustomAlarmService.class));
        } catch (Throwable t) {
            Log.w(TAG, "stop ringing failed", t);
        }
        updateRinging();
        refreshAlarms();
    }

    // ---- 상태 표시 ----

    private void updateStatus() {
        boolean enabled = Prefs.enabled(this);
        if (swEnable.isChecked() != enabled) {
            binding = true;
            swEnable.setChecked(enabled);
            binding = false;
        }

        if (!enabled) {
            tvStatus.setText("시보가 꺼져 있습니다");
            tvStatus.setTextColor(getColor(R.color.text_sub));
            tvNext.setText("켜면 다음 시보 시각을 알려 드립니다");
        } else {
            long next = SiboTime.nextTrigger(this);
            if (next <= 0L) {
                tvStatus.setText("울릴 시각이 없습니다");
                tvStatus.setTextColor(getColor(R.color.warn));
                tvNext.setText("정시나 30분 중 하나를 골라 주세요");
            } else {
                tvStatus.setText("다음 시보 " + SiboTime.clockText(next));
                StringBuilder sb = new StringBuilder();
                sb.append(SiboTime.remainingText(next));
                sb.append(" · ");
                sb.append(Prefs.onHour(this) ? "정시" : "");
                if (Prefs.onHour(this) && Prefs.onHalf(this)) {
                    sb.append("·30분");
                } else if (!Prefs.onHour(this) && Prefs.onHalf(this)) {
                    sb.append("30분만");
                }
                sb.append(" · ").append(modeText());
                if (Prefs.nightEnabled(this)) {
                    sb.append(" · 야간 무음 ")
                            .append(SiboTime.hhmm(Prefs.nightStart(this)))
                            .append("~")
                            .append(SiboTime.hhmm(Prefs.nightEnd(this)));
                }
                tvStatus.setTextColor(getColor(R.color.text_main));
                tvNext.setText(sb.toString());
            }
        }
        updatePermissionRows();
        updateRinging();
    }

    private void updatePermissionRows() {
        boolean exact = AlarmScheduler.canScheduleExact(this);
        tvPermAlarm.setText("정확한 알람 · " + (exact ? "허용됨" : "필요"));
        tvPermAlarm.setTextColor(getColor(exact ? R.color.text_main : R.color.warn));

        boolean notif = hasNotificationPermission();
        tvPermNotif.setText("알림 · " + (notif ? "허용됨" : "필요"));
        tvPermNotif.setTextColor(getColor(notif ? R.color.text_main : R.color.warn));

        boolean battery = isIgnoringBattery();
        tvPermBattery.setText("배터리 최적화 제외 · " + (battery ? "설정됨" : "권장"));
        tvPermBattery.setTextColor(getColor(battery ? R.color.text_main : R.color.warn));
    }

    private boolean hasNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isIgnoringBattery() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (hasNotificationPermission()) {
            return;
        }
        try {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        } catch (Throwable t) {
            Log.w(TAG, "notification request failed", t);
        }
    }

    // ---- 권한 설정 화면으로 이동 ----

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !AlarmScheduler.canScheduleExact(this)) {
            try {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                return;
            } catch (Throwable t) {
                Log.w(TAG, "exact alarm settings failed", t);
            }
        }
        openAppSettings();
    }

    private void openNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            requestNotificationPermissionIfNeeded();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Throwable t) {
            openAppSettings();
        }
    }

    private void openBatterySettings() {
        if (isIgnoringBattery()) {
            toast("이미 배터리 최적화에서 제외되어 있습니다.");
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return;
        } catch (Throwable t) {
            Log.w(TAG, "battery request failed", t);
        }
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            startActivity(intent);
        } catch (Throwable t) {
            openAppSettings();
        }
    }

    private void openAppSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable t) {
            toast("설정 화면을 열 수 없습니다.");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // ---- 생명주기 ----

    @Override
    protected void onResume() {
        super.onResume();
        loadSettings();
        if (Prefs.enabled(this)) {
            // 앱을 다시 열면 예약을 한 번 더 확실히 잡아 둔다.
            AlarmScheduler.schedule(this);
        }
        // 앱을 다시 열 때 지정 알람 목록과 예약도 다시 맞춘다.
        CustomAlarmScheduler.rescheduleAll(this);
        refreshAlarms();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updatePermissionRows();
    }
}
