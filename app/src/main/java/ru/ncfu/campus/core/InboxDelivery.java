package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Compare complete portal snapshots. The first successful scan seeds existing history silently. */
public final class InboxDelivery {
    private InboxDelivery() {}

    public static List<CampusNotification> newUnread(List<CampusNotification> snapshot, Set<String> seen) {
        List<CampusNotification> deliver = new ArrayList<>();
        if (seen == null) return deliver;
        Set<String> known = new HashSet<>(seen);
        for (CampusNotification item : snapshot) {
            if (!item.id.isEmpty() && known.add(item.id) && item.unread) deliver.add(item);
        }
        return deliver;
    }
}
