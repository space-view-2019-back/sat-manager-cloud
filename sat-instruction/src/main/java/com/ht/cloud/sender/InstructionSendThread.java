package com.ht.cloud.sender;

import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.utils.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
public class InstructionSendThread extends Thread {
    /**
     * 线程锁
     */
    private final Object lock = new Object();

    /**
     * 线程名
     */
    private String threadName;

    /**
     * 暂停标志
     */
    private Boolean isSuspend = false;

    /**
     * 中止标志
     */
    private Boolean isStop = false;

    /**
     * 待发送的指令List
     */
    private List<RTelemetryPlanInstruction> instructionList = new ArrayList<>();

    /**
     * 指令对应的遥测圈次
     */
    private Long telemetryPlanId;

    public InstructionSendThread(String threadName) {
        this.threadName = threadName;
        log.info("{}指令发送线程已创建！", this.threadName);
    }

    @Override
    public void run() {
        while (true) {
            /* 暂停线程 */
            while (!this.isStop && this.isSuspend) {
                this.onSuspend();
            }

            /* 执行线程内容 */
            this.onRunning();

            /* 中止线程 */
            if (this.isStop) {
                log.info("{}指令发送线程，已结束！", this.threadName);
                break;
            }

            /* 一段时间执行一次 */
            ThreadUtil.safeSleep(500);
        }
    }

    /**
     * 线程暂停
     */
    public void suspendThread() {
        this.isSuspend = true;
    }

    /**
     * 线程继续
     */
    public void resumeThread() {
        this.isSuspend = false;
        synchronized (this.lock) {
            this.lock.notify();
        }
    }

    /**
     * 线程中止
     */
    public void stopThread() {
        this.isStop = true;
    }

    /**
     * 这个方法只能在run 方法中实现，不然会阻塞主线程，导致页面无响应
     */
    private void onSuspend() {
        log.info("{}指令发送线程，已暂停！", this.threadName);
        synchronized (this.lock) {
            try {
                this.lock.wait();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 线程工作时执行的内容
     */
    private void onRunning() {
        log.info("{}指令发送线程，正在工作中！", this.threadName);
    }

    /**
     * 在待发送指令队列末尾添加新指令
     */
    public void addInstructionToLast(List<RTelemetryPlanInstruction> data) {
        this.instructionList.addAll(data);
    }

    /**
     * 在待发送指令队列末尾添加新指令
     */
    public void addInstructionToFirst(List<RTelemetryPlanInstruction> data) {
        data.addAll(this.instructionList);
        this.instructionList = data;
    }


    public static void main(String[] args) {
        InstructionSendThread sendThread = new InstructionSendThread("苏丹一号");
        Thread thread = new Thread(sendThread);
        thread.start();
        ThreadUtil.safeSleep(2000);
        sendThread.suspendThread();
        ThreadUtil.safeSleep(2000);
        sendThread.resumeThread();
        ThreadUtil.safeSleep(2000);
        sendThread.stopThread();
    }
}

