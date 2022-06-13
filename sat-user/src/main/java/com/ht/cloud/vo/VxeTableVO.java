 package com.ht.cloud.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class VxeTableVO {

    /**
     * ID
     */
    private String id;

    /**
     * 父级Id
     */
    private String parentId;

    /**
     * 名称
     */
    private String name;

    /**
     * 0 正常 1 添加 2 移除
     */
    private Integer status;

    public VxeTableVO(String name, String id) {
        super();
        this.id = id;
        this.name = name;
        this.status = 0;
    }

    public VxeTableVO(String id, String parentId, String name) {
        super();
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.status = 0;
    }
    
}
