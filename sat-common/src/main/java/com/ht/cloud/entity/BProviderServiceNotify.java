package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2021-07-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProviderServiceNotify implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long providerId;

    private String callUrl;

    private String contentType;

    private String funCode;

    private String funDesc;

    private String requestMethod;
    
    private String header;

}
