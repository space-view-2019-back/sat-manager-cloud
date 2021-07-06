package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-06
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BDataBlockTypeDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数描述
     */
    private String description;

    /**
     * 参数类型 1-固定值 2-可选值 3-用户输入值
     */
    private Integer type;

    /**
     * 参数值类型，1-Double 2-Float 3-Integer 4-Long1
     */
    private Integer valueType;

    /**
     * 参数值，十六进制，
     * 若type=1，则此字段存储固定值
     * 若type=2，则选用此字段内容作用可选值
     * 若type=3，则此字段作为默认值
     */
    private String valueOption;

    /**
     * 参数值校验正则
     */
    private String valueRegex;

    /**
     * 参数值单位
     */
    private String valueUnit;

    /**
     * 参数字节偏移量
     */
    private Integer byteOffset;

    /**
     * 参数字节长度
     */
    private Integer byteLength;

    /**
     * 数据块类型表id，对应b_data_block_type表id
     */
    private Long dataBlockTypeId;


}
