package com.ht.cloud.lifecycle;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.ht.cloud.service.IQuartzService;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IQuartzService taskService;

    @Override
    public void run(ApplicationArguments args) {
//        this.runQuartzTask();
    }

    /**
     * 启动定时任务
     */
    private void runQuartzTask() {
        taskService.timingTask();
        log.info("=============Quartz Task Start Success!===============");
    }
}
