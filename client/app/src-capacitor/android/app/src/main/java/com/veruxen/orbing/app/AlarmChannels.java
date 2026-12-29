package com.veruxen.orbing.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.provider.Settings;

/**
 * アラーム用通知チャンネルの作成。
 * Capacitor LocalNotifications プラグインは raw リソースの音しか指定できないため、
 * 端末標準のアラーム音 (RingtoneManager.TYPE_ALARM) を使うチャンネルは
 * ネイティブ側で作成する。
 * チャンネルの音・振動は作成後にアプリから変更できず、削除→再作成しても
 * OS が旧設定を復元するため、ID を変えた新チャンネルとして作成する
 * （旧 ID のチャンネルは削除する）。
 */
public final class AlarmChannels {

    private static final String CHANNEL_SOUND_VIBRATE = "alarm-v2-sound-vibrate";
    private static final String CHANNEL_SOUND = "alarm-v2-sound";
    private static final String CHANNEL_VIBRATE = "alarm-v2-vibrate";

    /** raw/alarm.wav を使っていた旧版のチャンネル ID */
    private static final String[] LEGACY_CHANNELS = { "alarm-sound-vibrate", "alarm-sound", "alarm-vibrate" };

    private static final long[] VIBRATION_PATTERN = { 0, 900, 300, 900, 300 };

    private AlarmChannels() {}

    /**
     * アラームチャンネルを用意する。アプリ起動時に呼ぶ。
     * @param context コンテキスト
     */
    public static void ensure(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        for (String legacyId : LEGACY_CHANNELS) {
            manager.deleteNotificationChannel(legacyId);
        }
        AudioAttributes alarmAudio = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        Uri alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (alarmSound == null) alarmSound = Settings.System.DEFAULT_ALARM_ALERT_URI;

        createChannel(manager, CHANNEL_SOUND_VIBRATE, "アラーム (音と振動)", "予定に紐づくアラームを音と振動で鳴らす", NotificationManager.IMPORTANCE_MAX, alarmSound, alarmAudio, true);
        createChannel(manager, CHANNEL_SOUND, "アラーム (音)", "予定に紐づくアラームを音で鳴らす", NotificationManager.IMPORTANCE_MAX, alarmSound, alarmAudio, false);
        createChannel(manager, CHANNEL_VIBRATE, "アラーム (振動)", "予定に紐づくアラームを振動で鳴らす", NotificationManager.IMPORTANCE_HIGH, null, null, true);
    }

    /**
     * チャンネルを作成する。既にあれば既存設定を尊重してそのまま残す
     */
    private static void createChannel(NotificationManager manager, String id, String name, String description, int importance, Uri sound, AudioAttributes audio, boolean vibrate) {
        if (manager.getNotificationChannel(id) != null) return;
        NotificationChannel channel = new NotificationChannel(id, name, importance);
        channel.setDescription(description);
        channel.enableVibration(vibrate);
        if (vibrate) channel.setVibrationPattern(VIBRATION_PATTERN);
        channel.setSound(sound, audio);
        manager.createNotificationChannel(channel);
    }
}
