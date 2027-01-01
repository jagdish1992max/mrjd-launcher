package in.mrjd.launcher;

import android.service.notification.NotificationListenerService;

public class NotifService extends NotificationListenerService {
    static NotifService instance;

    @Override
    public void onListenerConnected() {
        instance = this;
    }

    @Override
    public void onListenerDisconnected() {
        instance = null;
    }
}
