package com.ht.cloud.service.impl;

import java.util.List;

import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.ObjectAlreadyExistsException;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ht.cloud.entity.SScheduleJob;
import com.ht.cloud.enums.JobOperateEnum;
import com.ht.cloud.quartz.QuartzFactory;
import com.ht.cloud.service.IQuartzService;
import com.ht.cloud.service.ISScheduleJobService;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.quartz.QuartzUtils;

/**
 * @program: SatManager
 * @description: 具体的任务调度以及触发设置
 * @author: JiachengLai
 * @create: 2020-01-16
 **/

@Service("quartzService")
@Transactional
public class IQuartzServiceImpl implements IQuartzService {

    /**
     * 调度器
     */
    @Autowired
    private Scheduler scheduler;

    @Autowired
    @Lazy
    private ISScheduleJobService scheduleJobService;

    @Override
    public void timingTask() {
        //查询数据库是否存在需要定时的任务
        List<SScheduleJob> scheduleJobs = scheduleJobService.list();
        if (scheduleJobs == null) {
            return;
        }
        for (SScheduleJob scheduleJob : scheduleJobs) {
            this.addJob(scheduleJob);
        }
    }

    @Override
    public void addJob(SScheduleJob job) {
        /* 若该计划任务无法执行 则直接返回 */
        if (!QuartzUtils.isCanDoExpression(job.getCronExpression())) {
            return;
        }

        try {
            //创建触发器
            Trigger trigger = TriggerBuilder.newTrigger().withIdentity(job.getJobName())
                    .withSchedule(CronScheduleBuilder.cronSchedule(job.getCronExpression()))
                    .startNow()
                    .build();

            //创建任务
            JobDetail jobDetail = JobBuilder.newJob(QuartzFactory.class)
                    .withIdentity(job.getJobName())
                    .build();

            //传入调度的数据，在QuartzFactory中需要使用
            jobDetail.getJobDataMap().put("scheduleJob", job);

            //传递参数
            String invokeParam = job.getInvokeParam();
            if (StrUtil.isNotBlank(invokeParam)) {
                trigger.getJobDataMap().put("invokeParam", invokeParam);
            }

            //调度作业
            scheduler.scheduleJob(jobDetail, trigger);

        } catch (ObjectAlreadyExistsException e) {

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void operateJob(JobOperateEnum jobOperateEnum, SScheduleJob job) throws SchedulerException {
        JobKey jobKey = new JobKey(job.getJobName());
        JobDetail jobDetail = scheduler.getJobDetail(jobKey);
        if (jobDetail == null) {
            //抛异常
        }
        switch (jobOperateEnum) {
            case START:
                scheduler.resumeJob(jobKey);
                break;
            case PAUSE:
                scheduler.pauseJob(jobKey);
                break;
            case DELETE:
                scheduler.deleteJob(jobKey);
                break;
        }
    }

    @Override
    public void startAllJob() throws SchedulerException {
        scheduler.start();
    }

    @Override
    public void pauseAllJob() throws SchedulerException {
        scheduler.standby();
    }
}