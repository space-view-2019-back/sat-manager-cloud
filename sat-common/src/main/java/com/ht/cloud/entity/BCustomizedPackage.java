package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2022-06-22
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BCustomizedPackage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 自定义包代号
     */
    private String pkgCode;

    /**
     * 自定义包名称
     */
    private String pkgDesc;

    /**
     * 卫星id，对应b_satellite
     */
    private Long satelliteId;

    /**
     * 用户id，对应s_user,有用户id则为用户私有的，无用户id则为公共的
     */
    private Long userId;

    /**
     * 自定义包创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 自定义包时间配置（用于协议类型包）
     */
    private String timeConfig;

    /**
     * 包内容（用于协议类型包）
     */
    @TableField(exist = false)
    private String data;

    /**
     * 获取TimeConfig对象
     */
    public TimeConfig getTimeConfigObj() {
        if(StrUtil.isNotEmpty(timeConfig)){
            return JacksonUtil.parseObject(timeConfig, TimeConfig.class);
        }
        return null;
    }

    @Data
    public static class TimeConfig {
        /**
         * 秒值字节偏移量
         */
        private Integer secondOffset;

        /**
         * 秒值字节长度
         */
        private Integer secondLen;

        /**
         * 秒值字节掩码
         */
        private String secondMask;

        /**
         * 毫秒值字节偏移量
         */
        private Integer millisecondOffset;

        /**
         * 毫秒值字节长度
         */
        private Integer millisecondLen;

        /**
         * 毫秒值字节掩码
         */
        private String millisecondMask;

        /**
         * 基准时间
         */
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime baseTime;
    }
}
