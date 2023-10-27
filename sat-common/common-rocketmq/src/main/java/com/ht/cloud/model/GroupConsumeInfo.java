package com.ht.cloud.model;

import lombok.Data;
import org.apache.rocketmq.common.protocol.heartbeat.ConsumeType;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;

/**
 * GroupConsumeInfo 类用于描述一个RocketMQ消费组的信息。
 * 包括了消费组名称、版本、消息数量、消费类型、消息模型、消费速度(TPS)和消费延迟等。
 */
@Data
public class GroupConsumeInfo implements Comparable<GroupConsumeInfo> {
    /**
     * 消费组名称
     */
    private String group;
    /**
     * 消费组使用的版本
     */
    private String version;
    /**
     * 消费的消息数量
     */
    private int count;
    /**
     * 消费类型（例如：顺序消费，同时消费等）
     */
    private ConsumeType consumeType;
    /**
     * 消息模型（例如：集群模式，广播模式等）
     */
    private MessageModel messageModel;
    /**
     * 消费的吞吐量（TPS）
     */
    private int consumeTps;
    /**
     * 总的消费延迟（剩余多少消息未消费）
     */
    private long diffTotal = -1;

    @Override
    public int compareTo(GroupConsumeInfo o) {
        if (this.count != o.count) {
            return Integer.compare(o.count, this.count);
        }
        return Long.compare(o.diffTotal, this.diffTotal);
    }
}
