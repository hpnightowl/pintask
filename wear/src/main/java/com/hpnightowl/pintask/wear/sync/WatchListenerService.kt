package com.hpnightowl.pintask.wear.sync

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService

class WatchListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        WearSyncRepository.getInstance(this).onDataChanged(events)
    }
}
