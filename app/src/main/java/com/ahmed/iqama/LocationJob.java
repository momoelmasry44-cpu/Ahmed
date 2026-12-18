package com.ahmed.iqama;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Refreshes the position and the times every few hours, even when the app is closed. */
public class LocationJob extends JobService {
    static void ensure(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(7) != null) return;
        js.schedule(new JobInfo.Builder(7, new ComponentName(c, LocationJob.class))
                .setPeriodic(2 * 3600 * 1000L).setPersisted(true).build());
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        LocationUpdater.update(this, () -> jobFinished(params, false));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return false; }
}
