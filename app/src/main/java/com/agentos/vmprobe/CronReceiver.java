package com.agentos.vmprobe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 周期任务的闹钟入口：系统闹钟到点后只做一件事——把真正干活的 {@link CronService} 叫起来。
 *
 * <p>为什么不在接收器里直接跑命令：广播接收器只有十秒左右寿命，一条 `apt-get update` 能跑几分钟，
 * 跑一半被杀留下的半截状态比「没跑」更难查。前台服务能把进程钉住。
 */
public class CronReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        int id = intent != null ? intent.getIntExtra("id", 0) : 0;
        if (id <= 0) return;
        CronService.start(c, id);
    }
}