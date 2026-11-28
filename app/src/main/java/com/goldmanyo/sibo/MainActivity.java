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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Calendar;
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
    private Button btnNightStart;
    private Button btnNightEnd;
    private Button btnTest;

    private boolean binding;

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
        btnNightStart = findViewById(R.id.btn_night_start);
        btnNightEnd = findViewById(R.id.btn_night_end);
        btnTest = findViewById(R.id.btn_test);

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
        } else {
            rbBoth.setChecked(true);
        }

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
            } else {
                Prefs.setMode(this, Prefs.MODE_BOTH);
            }
            updateStatus();
        });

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
            toast("시보음을 들려 드립니다.");
        } catch (Throwable t) {
            Log.w(TAG, "test failed", t);
            toast("테스트 재생을 시작하지 못했습니다.");
        }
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
