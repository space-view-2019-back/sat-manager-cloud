package com.ht.cloud.quartz;

import java.lang.reflect.Method;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.springframework.context.annotation.Profile;

import com.ht.cloud.entity.SScheduleJob;

import cn.hutool.extra.spring.SpringUtil;
import lombok.extern.log4j.Log4j;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description: 任务调度工厂
 * @author: JiachengLai
 * @create: 2020-01-16
 **/
@Profile("!test")
@Slf4j
public class QuartzFactory implements Job {

    @Override
    public void execute(JobExecutionContext jobExecutionContext) {
        //获取调度数据
        SScheduleJob scheduleJob = (SScheduleJob) jobExecutionContext.getMergedJobDataMap().get("scheduleJob");

        //获取对应的Bean ????
        Object object = SpringUtil.getBean(scheduleJob.getBeanName());
        try {
            //利用反射执行对应方法
            Method method = object.getClass().getMethod(scheduleJob.getMethodName(), JobExecutionContext.class);
            // Method method = object.getClass().getMethod(scheduleJob.getMethodName());
            method.invoke(object, jobExecutionContext);
        } catch (Exception e) {
            log.error("msg", e);
        }
    }
}