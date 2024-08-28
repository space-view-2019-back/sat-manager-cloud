package com.ht.cloud.model.entity;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2024-08-22
 */
@Data
@NoArgsConstructor
@TableName("r_ais_push_history")
public class RAisPushHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * ID
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 文件历史ID
     */
    private Long historyId;

    /**
     * 推送类型： 1，船讯网 2，瓯海星
     */
    private Integer pushChannel;

    /**
     * 推送开始索引
     */
    private Integer pushStartIdx;

    /**
     * 推送状态
     */
    private Integer pushStatus;

    /**
     * 推送数量
     */
    private Integer pushCount;

    /**
     * 推送文件路径
     */
    private String pushObsPath;

    /**
     * 推送时间
     */
    private LocalDateTime pushTime;

    /**
     * 推送描述
     */
    private String pushDesc;

    /**
     * 推送结束索引
     */
    private Integer pushEndIdx;

    /**
     * 推送详情
     */
    private String pushDetail;

    /**
     * AIS提取详情
     */
    private String aisTotalInfo;

    public RAisPushHistory(Long historyId, String pushObsPath) {
        this.historyId = historyId;
        this.pushObsPath = pushObsPath;
        this.pushStartIdx = 0;
        this.pushChannel = 3;
        this.pushStatus = 2;
        this.pushTime = LocalDateTime.now();
    }

    public void appendDesc(String desc) {
        String append = String.format("==>>【%s】%s%s", LocalDateTimeUtil.formatNormal(LocalDateTime.now()), desc, StrUtil.CRLF);
        if (StrUtil.isBlank(pushDesc)) {
            pushDesc = "";
        }
        pushDesc += append;
    }

    public void putPushCount(Integer pushCount) {
        this.pushCount = pushCount;
        this.pushEndIdx = pushCount;
    }

}
