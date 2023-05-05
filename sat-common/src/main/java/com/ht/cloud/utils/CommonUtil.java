package com.ht.cloud.utils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import cn.hutool.core.bean.BeanUtil;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.TaskDataHandleTypeDTO;
import com.ht.cloud.enums.TaskDataSubTypeEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;

import cn.hutool.core.collection.CollectionUtil;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-03
 **/

public class CommonUtil {
    /**
     * 在Integer数组中二分查找数组中最接近目标数的数的索引
     */
    public static int binarySearch(List<Double> arr, Double targetNum) {
        int left = 0, right = 0;
        for (right = arr.size() - 1; left != right; ) {
            int midIndex = (right + left) / 2;
            int mid = (right - left);
            double midValue = arr.get(midIndex);
            if (targetNum == midValue) {
                return midIndex;
            }

            if (targetNum > midValue) {
                left = midIndex;
            } else {
                right = midIndex;
            }

            if (mid <= 2) {
                break;
            }
        }

        return (arr.get(right) - arr.get(left)) / 2 > targetNum ? right : left;
    }

    /**
     * 检查所给字符串参数是否都不为空
     */
    public static boolean checkStringsNotBlank(String... args) {
        for (String temp : args) {
            if (StrUtil.isBlank(temp)) {
                return false;
            }
        }
        return true;
    }
    
    /**
     * 根据子类型获取对应的参数值
     * @param options
     * @param subTypeEnum
     * @return
     */
    public static String getOptionVal(List<TaskDataHandleTypeDTO> options,TaskDataSubTypeEnum subTypeEnum) {
        for(TaskDataHandleTypeDTO option:options) {
            if(CollectionUtil.isNotEmpty(option.getOptions())) {
               String ret =  getOptionVal(option.getOptions(), subTypeEnum);
               if(null != ret) {
                   return ret;
               }
            }
            if(subTypeEnum.getSubType().equals(option.getHandleType())) {
                return option.getSelected().get(0).toString();
            }
        }
        return null;
    }
    /**
     * 根据渠道返回处理类型
     * @param options
     * @param channel
     * @return
     */
    public static int getTaskDataHandleType(List<TaskDataHandleTypeDTO> options,String channel) {
        for(TaskDataTypeEnum checkEnum:TaskDataTypeEnum.values()) {
            TaskDataHandleTypeDTO  option = getTaskDataHandleType(options, checkEnum.getType());
            if(!TaskDataTypeEnum.IMAGING_TASK_FILE.equals(checkEnum)) {
                if(null != option && channel.equals(option.getChannel())) {
                    return checkEnum.getType();
                }
            }else {
                for(TaskDataHandleTypeDTO subOption:option.getOptions().get(0).getOptions()) {
                    if(channel.equals(subOption.getValue())) {
                        return option.getHandleType();
                    }
                }
            }
        }
        return 0;
    }
    
    /**
     * 根据处理类型返回配置信息
     * @param options
     * @param handleType
     * @return
     */
    public static TaskDataHandleTypeDTO getTaskDataHandleType(List<TaskDataHandleTypeDTO> options,Integer handleType) {
        for(TaskDataHandleTypeDTO option:options) {
            if(option.getHandleType().equals(handleType)) {
                return option;
            }
        }
        return null;
    }

    public static long getUnixTime(LocalDateTime dateTime){
        return dateTime.toInstant(ZoneOffset.of("+8")).toEpochMilli();
    }

    public static <T> PageDTO<T>  calcPageLimit(PageDTO pageDTO){
        if(pageDTO.getCurrentPage() < 1){
            pageDTO.setCurrentPage(1);
        }
        if(pageDTO.getPageSize() < 1000){
            pageDTO.setPageSize(1000);
        }
        PageDTO retPage = new PageDTO<>();
        pageDTO.setLimitSql(String.format(SystemGlobalConstant.LAST_FMT,pageDTO.getPageSize(),(pageDTO.getCurrentPage()-1)*pageDTO.getPageSize()));
        BeanUtil.copyProperties(pageDTO,retPage);
        return retPage;
    }
    
}