package com.ht.cloud.aspect;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ClassUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.RedisMessage;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Slf4j
@Aspect
@Component
public class AitRequestAspect {

    @Autowired
    private IRedisService redisService;

    @Pointcut("@annotation(com.ht.cloud.annotation.AitRequest)")
    public void serviceMethod() {
    }

    @Around("serviceMethod()")
    public CommonResponse<?> doAround(ProceedingJoinPoint proceedingJoinPoint) throws Throwable {
        String className = proceedingJoinPoint.getTarget().getClass().getSimpleName(); // 获取类名
        String methodName = proceedingJoinPoint.getSignature().getName(); // 获取方法名
        Object[] args = proceedingJoinPoint.getArgs(); // 获取方法参数
        String paramData = StrUtil.EMPTY,paramClass = StrUtil.EMPTY;
        log.info(className + "." + methodName + " is executing with args " + Arrays.toString(args));
        //空逻辑不需要执行
        if(ArrayUtil.isNotEmpty(args)){
            paramData = JacksonUtil.toJsonString(args[0]);
            paramClass = args[0].getClass().getName();
        }
        //通过发布订阅，等待业务逻辑执行
        RedisMessage redisMessage =  new RedisMessage(className,methodName,paramData,paramClass);
        redisService.convertAndSend(RedisGlobalConstant.STRING_AIT_MESSAGE_RECEIVE,redisMessage);
        //最大超时时间 30S
        int lockCount = 1;
        while (lockCount < 600){
            Object redisObj = redisService.hGet(RedisGlobalConstant.STRING_AIT_DATA_STORAGE,redisMessage.getMessageId());
            if(ObjectUtil.isNotNull(redisObj)){
                RedisMessage retMsg = (RedisMessage)redisObj;
                redisService.hDel(RedisGlobalConstant.STRING_AIT_DATA_STORAGE,redisMessage.getMessageId());
                return  JacksonUtil.parseObject(retMsg.getParamData(), ClassUtil.loadClass(retMsg.getParamClass()));
            }
            ThreadUtil.safeSleep(50);
            lockCount++;
        }
        return CommonResponse.error("查询失败");
    }
}
