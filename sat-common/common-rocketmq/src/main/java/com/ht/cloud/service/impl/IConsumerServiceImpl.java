package com.ht.cloud.service.impl;

import com.ht.cloud.service.IConsumerService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.tools.admin.DefaultMQAdminExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class IConsumerServiceImpl implements IConsumerService {
    @Autowired
    protected DefaultMQAdminExt mqAdminExt;

}
