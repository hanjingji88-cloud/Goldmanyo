package com.goldmanyo.sibo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 지정 알람 목록을 SharedPreferences 에 JSON 으로 보관한다.
 */
public final class AlarmStore {

    private static final String FILE = "goldmanyo_alarms";
    private static final String KEY_ITEMS = "items";

    private AlarmStore() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** 시각 순으로 정렬된 전체 목록. */
    public static List<AlarmItem> all(Context context) {
        List<AlarmItem> out = new ArrayList<>();
        String raw = prefs(context).getString(KEY_ITEMS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                AlarmItem item = fromJson(o);
                if (item != null) {
                    out.add(item);
                }
            }
        } catch (Throwable ignored) {
            // 저장된 값이 깨졌으면 빈 목록으로 본다.
        }
        Collections.sort(out, new Comparator<AlarmItem>() {
            @Override
            public int compare(AlarmItem a, AlarmItem b) {
                int ka = a.hour * 60 + a.minute;
                int kb = b.hour * 60 + b.minute;
                if (ka != kb) {
                    return ka - kb;
                }
                return a.id - b.id;
            }
        });
        return out;
    }

    public static AlarmItem find(Context context, int id) {
        if (id <= 0) {
            return null;
        }
        for (AlarmItem item : all(context)) {
            if (item.id == id) {
                return item;
            }
        }
        return null;
    }

    /** 같은 id 가 있으면 바꾸고, 없으면 새로 넣는다. */
    public static void save(Context context, AlarmItem item) {
        List<AlarmItem> list = all(context);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == item.id) {
                list.set(i, item.copy());
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(item.copy());
        }
        write(context, list);
    }

    public static void delete(Context context, int id) {
        List<AlarmItem> list = all(context);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id == id) {
                list.remove(i);
            }
        }
        write(context, list);
    }

    public static void setEnabled(Context context, int id, boolean enabled) {
        AlarmItem item = find(context, id);
        if (item == null) {
            return;
        }
        item.enabled = enabled;
        save(context, item);
    }

    /** 새 알람에 줄 id. 1부터 시작하고 지운 id 는 다시 쓰지 않는다. */
    public static int newId(Context context) {
        int max = 0;
        for (AlarmItem item : all(context)) {
            if (item.id > max) {
                max = item.id;
            }
        }
        return max + 1;
    }

    private static void write(Context context, List<AlarmItem> list) {
        JSONArray arr = new JSONArray();
        for (AlarmItem item : list) {
            try {
                arr.put(toJson(item));
            } catch (Throwable ignored) {
            }
        }
        prefs(context).edit().putString(KEY_ITEMS, arr.toString()).apply();
    }

    private static JSONObject toJson(AlarmItem item) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", item.id);
        o.put("h", item.hour);
        o.put("m", item.minute);
        o.put("repeat", item.repeatType);
        o.put("days", item.daysMask);
        o.put("dur", item.durationSec);
        o.put("text", item.text == null ? "" : item.text);
        o.put("mode", item.mode);
        o.put("on", item.enabled);
        return o;
    }

    private static AlarmItem fromJson(JSONObject o) {
        try {
            AlarmItem item = new AlarmItem();
            item.id = o.optInt("id", 0);
            if (item.id <= 0) {
                return null;
            }
            item.hour = o.optInt("h", 0);
            item.minute = o.optInt("m", 0);
            item.repeatType = o.optInt("repeat", AlarmTimeCalc.R_ONCE);
            item.daysMask = o.optInt("days", AlarmTimeCalc.MASK_NONE);
            item.durationSec = AlarmDuration.clamp(o.optInt("dur", AlarmDuration.DEFAULT_SECONDS));
            item.text = o.optString("text", "");
            item.mode = o.optInt("mode", AlarmItem.SOUND_BOTH);
            item.enabled = o.optBoolean("on", true);
            if (item.hour < 0 || item.hour > 23 || item.minute < 0 || item.minute > 59) {
                return null;
            }
            return item;
        } catch (Throwable t) {
            return null;
        }
    }
}
