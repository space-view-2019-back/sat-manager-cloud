package com.ht.cloud.bo;

import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.enums.WatchTargetEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AutoHandleMessage implements Serializable {

    /**
     * 卫星ID
     */
    private  Long satelliteId;


    /**
     * 错误信息
     */
    private  String errorMsg;

    /**
     * 处置内容
     */
    private  String handleConfig;

    /**
     *  判断类型
     */
    private WatchTargetEnum target;

    /**
     * 处理ID
     */
    private  Long handleId;

}
