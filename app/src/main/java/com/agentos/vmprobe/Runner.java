package com.agentos.vmprobe;

import android.content.Context;

/**
 * 进程内唯一的 {@link TaskRunner}。
 *
 * <p>为什么需要它：任务列表落在一个 `tasks/index.tsv` 里，而写入是「把内存里的整张表重写一遍」。
 * 界面和后台的周期任务如果各建一个 TaskRunner，两份内存表互相覆盖，用户会看到任务凭空少一条。
 * 所以谁先起来谁建，后面的人共用同一个。
 */
final class Runner {

    private static TaskRunner inst;

    private Runner() {
    }

    static synchronized TaskRunner get(Context c) {
        if (inst == null) inst = new TaskRunner(c.getFilesDir());
        return inst;
    }

    /** 3.4.74：给 native 回调（onNativeMainExited）取单例用，可能为 null（还没人建过） */
    static synchronized TaskRunner peek() {
        return inst;
    }
}