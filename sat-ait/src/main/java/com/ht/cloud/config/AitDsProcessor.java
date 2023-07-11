package com.ht.cloud.config;

import com.baomidou.dynamic.datasource.processor.DsProcessor;
import com.ht.cloud.utils.ServiceUtil;
import org.aopalliance.intercept.MethodInvocation;


public  class AitDsProcessor extends DsProcessor {

    /**
     * session开头
     */
    private static final String SESSION_PREFIX = "#ait-ds";

    @Override
    public boolean matches(String key) {
        return key.startsWith(SESSION_PREFIX);
    }

    @Override
    public String doDetermineDatasource(MethodInvocation invocation, String key) {
        return ServiceUtil.threadLocal.get();
    }
}
