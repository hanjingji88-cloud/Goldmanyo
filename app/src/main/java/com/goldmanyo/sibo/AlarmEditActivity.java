package com.goldmanyo.sibo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Calendar;

/**
 * 지정 알람 하나를 추가하거나 고치는 화면.
 * 시각·요일·지속 시간·TTS 멘트·소리 방식을 정하고 바로 테스트할 수 있다.
 */
public class AlarmEditActivity extends Activity {

    public static final String EXTRA_ID = "alarm_id";

    private static final String TAG = "AlarmEdit";
    private static final int MAX_TEST_SECONDS = 10;

    private int alarmId;
    private boolean isNew;
    private boolean enabled = true;
    private boolean binding;

    private TimePicker tpTime;
    private RadioGroup rgRepeat;
    private RadioButton rbOnce;
    private RadioButton rbDaily;
    private RadioButton rbWeekday;
    private RadioButton rbWeekend;
    private RadioButton rbCustom;
    private LinearLayout llDays;
    private CheckBox[] dayBoxes;
    private int[] dayValues;
    private TextView tvRepeatNote;

    private SeekBar sbDuration;
    private TextView tvDuration;

    private RadioGroup rgSound;
    private EditText etText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm_edit);

        alarmId = getIntent().getIntExtra(EXTRA_ID, 0);
        isNew = alarmId <= 0;

        tpTime = findViewById(R.id.tp_time);
        rgRepeat = findViewById(R.id.rg_repeat);
        rbOnce = findViewById(R.id.rb_once);
        rbDaily = findViewById(R.id.rb_daily);
        rbWeekday = findViewById(R.id.rb_weekday);
        rbWeekend = findViewById(R.id.rb_weekend);
        rbCustom = findViewById(R.id.rb_custom);
        llDays = findViewById(R.id.ll_days);
        tvRepeatNote = findViewById(R.id.tv_repeat_note);
        sbDuration = findViewById(R.id.sb_duration);
        tvDuration = findViewById(R.id.tv_duration);
        rgSound = findViewById(R.id.rg_sound);
        etText = findViewById(R.id.et_text);

        dayBoxes = new CheckBox[]{
                findViewById(R.id.cb_sun),
                findViewById(R.id.cb_mon),
                findViewById(R.id.cb_tue),
                findViewById(R.id.cb_wed),
                findViewById(R.id.cb_thu),
                findViewById(R.id.cb_fri),
                findViewById(R.id.cb_sat)
        };
        dayValues = new int[]{
                Calendar.SUNDAY,
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY,
                Calendar.SATURDAY
        };

        ((TextView) findViewById(R.id.tv_edit_title))
                .setText(isNew ? "새 지정 알람" : "지정 알람 수정");
        findViewById(R.id.btn_delete).setVisibility(isNew ? View.GONE : View.VISIBLE);

        tpTime.setIs24HourView(true);
        loadAlarm();
        wireListeners();
    }

    private void loadAlarm() {
        binding = true;
        AlarmItem item = isNew ? null : AlarmStore.find(this, alarmId);
        if (item == null) {
            Calendar now = Calendar.getInstance();
            now.add(Calendar.MINUTE, 5);
            int minute = (now.get(Calendar.MINUTE) / 5) * 5;
            tpTime.setHour(now.get(Calendar.HOUR_OF_DAY));
            tpTime.setMinute(minute);

            rbOnce.setChecked(true);
            setDaysChecked(AlarmTimeCalc.MASK_NONE);
            sbDuration.setProgress(AlarmDuration.DEFAULT_SECONDS - 1);
            rbSound_both().setChecked(true);
            etText.setText("");
            enabled = true;
        } else {
            alarmId = item.id;
            enabled = item.enabled;
            tpTime.setHour(item.hour);
            tpTime.setMinute(item.minute);

            if (item.repeatType == AlarmTimeCalc.R_DAILY) {
                rbDaily.setChecked(true);
            } else if (item.repeatType == AlarmTimeCalc.R_WEEKDAYS) {
                rbWeekday.setChecked(true);
            } else if (item.repeatType == AlarmTimeCalc.R_WEEKEND) {
                rbWeekend.setChecked(true);
            } else if (item.repeatType == AlarmTimeCalc.R_CUSTOM) {
                rbCustom.setChecked(true);
            } else {
                rbOnce.setChecked(true);
            }
            setDaysChecked(item.daysMask);

            sbDuration.setProgress(AlarmDuration.clamp(item.durationSec) - 1);
            if (item.mode == AlarmItem.SOUND_VOICE) {
                ((RadioButton) findViewById(R.id.rb_sound_voice)).setChecked(true);
            } else if (item.mode == AlarmItem.SOUND_TONE) {
                ((RadioButton) findViewById(R.id.rb_sound_tone)).setChecked(true);
            } else if (item.mode == AlarmItem.SOUND_VIBRATE) {
                ((RadioButton) findViewById(R.id.rb_sound_vibrate)).setChecked(true);
            } else {
                rbSound_both().setChecked(true);
            }
            etText.setText(item.text == null ? "" : item.text);
        }
        binding = false;
        onRepeatChanged();
        onDurationChanged(sbDuration.getProgress() + 1);
    }

    private RadioButton rbSound_both() {
        return findViewById(R.id.rb_sound_both);
    }

    private void setDaysChecked(int mask) {
        for (int i = 0; i < dayBoxes.length; i++) {
            dayBoxes[i].setChecked((mask & AlarmTimeCalc.dayBit(dayValues[i])) != 0);
        }
    }

    private int checkedDaysMask() {
        int mask = 0;
        for (int i = 0; i < dayBoxes.length; i++) {
            if (dayBoxes[i].isChecked()) {
                mask |= AlarmTimeCalc.dayBit(dayValues[i]);
            }
        }
        return mask;
    }

    private void wireListeners() {
        rgRepeat.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                if (binding) {
                    return;
                }
                onRepeatChanged();
            }
        });

        for (final CheckBox box : dayBoxes) {
            box.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!binding) {
                    updateRepeatNote();
                }
            });
        }

        sbDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                onDurationChanged(progress + 1);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        bindPreset(R.id.btn_d5, 5);
        bindPreset(R.id.btn_d10, 10);
        bindPreset(R.id.btn_d30, 30);
        bindPreset(R.id.btn_d60, 60);
        bindPreset(R.id.btn_d120, 120);
        bindPreset(R.id.btn_d300, 300);

        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        findViewById(R.id.btn_test).setOnClickListener(v -> test());
        findViewById(R.id.btn_delete).setOnClickListener(v -> confirmDelete());
    }

    private void bindPreset(int viewId, final int seconds) {
        Button button = findViewById(viewId);
        button.setOnClickListener(v -> sbDuration.setProgress(AlarmDuration.clamp(seconds) - 1));
    }

    private void onRepeatChanged() {
        int repeatType = selectedRepeatType();
        boolean custom = repeatType == AlarmTimeCalc.R_CUSTOM;
        llDays.setVisibility(custom ? View.VISIBLE : View.GONE);
        if (custom && checkedDaysMask() == 0) {
            // 직접 고르기를 처음 열면 오늘 요일을 미리 골라 둔다.
            binding = true;
            int today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
            for (int i = 0; i < dayValues.length; i++) {
                dayBoxes[i].setChecked(dayValues[i] == today);
            }
            binding = false;
        }
        updateRepeatNote();
    }

    private void updateRepeatNote() {
        int repeatType = selectedRepeatType();
        if (repeatType == AlarmTimeCalc.R_ONCE) {
            tvRepeatNote.setText("한 번만 울리고 자동으로 꺼집니다.");
        } else if (repeatType == AlarmTimeCalc.R_CUSTOM && checkedDaysMask() == 0) {
            tvRepeatNote.setText("요일을 하나 이상 골라 주세요.");
        } else {
            tvRepeatNote.setText("다음 울림: " + AlarmTimeCalc.repeatText(repeatType, checkedDaysMask()));
        }
    }

    private void onDurationChanged(int seconds) {
        tvDuration.setText(AlarmDuration.text(seconds) + " 동안");
    }

    private int selectedRepeatType() {
        int checked = rgRepeat.getCheckedRadioButtonId();
        if (checked == R.id.rb_daily) {
            return AlarmTimeCalc.R_DAILY;
        }
        if (checked == R.id.rb_weekday) {
            return AlarmTimeCalc.R_WEEKDAYS;
        }
        if (checked == R.id.rb_weekend) {
            return AlarmTimeCalc.R_WEEKEND;
        }
        if (checked == R.id.rb_custom) {
            return AlarmTimeCalc.R_CUSTOM;
        }
        return AlarmTimeCalc.R_ONCE;
    }

    private int selectedMode() {
        int checked = rgSound.getCheckedRadioButtonId();
        if (checked == R.id.rb_sound_voice) {
            return AlarmItem.SOUND_VOICE;
        }
        if (checked == R.id.rb_sound_tone) {
            return AlarmItem.SOUND_TONE;
        }
        if (checked == R.id.rb_sound_vibrate) {
            return AlarmItem.SOUND_VIBRATE;
        }
        return AlarmItem.SOUND_BOTH;
    }

    private void collect(AlarmItem item) {
        item.hour = tpTime.getHour();
        item.minute = tpTime.getMinute();
        item.repeatType = selectedRepeatType();
        item.daysMask = checkedDaysMask();
        item.durationSec = AlarmDuration.clamp(sbDuration.getProgress() + 1);
        item.text = etText.getText() == null ? "" : etText.getText().toString().trim();
        item.mode = selectedMode();
        item.enabled = enabled;
    }

    private void save() {
        int repeatType = selectedRepeatType();
        if (repeatType == AlarmTimeCalc.R_CUSTOM && checkedDaysMask() == 0) {
            toast("요일을 하나 이상 골라 주세요.");
            return;
        }

        AlarmItem item = isNew ? new AlarmItem() : AlarmStore.find(this, alarmId);
        if (item == null) {
            item = new AlarmItem();
            isNew = true;
        }
        if (isNew) {
            item.id = AlarmStore.newId(this);
            item.enabled = true;
        }
        collect(item);
        if (isNew) {
            item.enabled = true;
        }
        AlarmStore.save(this, item);

        long next = item.enabled ? CustomAlarmScheduler.schedule(this, item)
                : -1L;
        if (!item.enabled) {
            CustomAlarmScheduler.cancel(this, item.id);
        }

        StringBuilder message = new StringBuilder("저장했습니다.");
        if (next > 0L) {
            message.append(" 다음 알람은 ").append(SiboTime.clockText(next)).append("입니다.");
        }
        if (!AlarmScheduler.canScheduleExact(this)) {
            message.append(" 정확한 알람 권한을 허용하면 더 정확히 울립니다.");
        }
        toast(message.toString());
        finish();
    }

    private void test() {
        AlarmItem item = new AlarmItem();
        collect(item);
        int seconds = Math.min(item.durationSec, MAX_TEST_SECONDS);
        String text = item.announceText();

        Intent service = new Intent(this, CustomAlarmService.class);
        service.setAction(CustomAlarmService.ACTION_START);
        service.putExtra(CustomAlarmService.EXTRA_ID, alarmId);
        service.putExtra(CustomAlarmService.EXTRA_TITLE, "지정 알람 테스트 · " + item.timeText());
        service.putExtra(CustomAlarmService.EXTRA_TEXT, text);
        service.putExtra(CustomAlarmService.EXTRA_MODE, item.mode);
        service.putExtra(CustomAlarmService.EXTRA_DURATION_MS, seconds * 1000L);
        service.putExtra(CustomAlarmService.EXTRA_TEST, true);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(service);
            } else {
                startService(service);
            }
            toast(AlarmDuration.text(seconds) + " 동안 테스트로 들려 드립니다.");
        } catch (Throwable t) {
            Log.w(TAG, "test failed", t);
            toast("테스트 재생을 시작하지 못했습니다.");
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("알람을 지울까요?")
                .setMessage("이 알람은 목록에서 사라지고 더 울리지 않습니다.")
                .setPositiveButton("지우기", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AlarmStore.delete(AlarmEditActivity.this, alarmId);
                        CustomAlarmScheduler.cancel(AlarmEditActivity.this, alarmId);
                        toast("알람을 지웠습니다.");
                        finish();
                    }
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
