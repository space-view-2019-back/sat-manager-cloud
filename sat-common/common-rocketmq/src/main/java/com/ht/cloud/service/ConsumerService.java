package com.ht.cloud.service;


import com.ht.cloud.model.GroupConsumeInfo;

import java.util.List;

public interface ConsumerService {
    List<GroupConsumeInfo> queryGroupList();

    GroupConsumeInfo queryGroup(String consumerGroup);

    long queryGroupMessageNum(String consumerGroup);
}
