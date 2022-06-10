 package com.ht.cloud.vo;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
 public class SelectVo {
    
    private String label;
    
    private String value;
    
    /**
     * 0 正常
     * 1 添加
     * 2 移除
     */
    private Integer status;
    
    private List<SelectVo> children  = new ArrayList<>();

    public SelectVo(String label, String value) {
        super();
        this.label = label;
        this.value = value;
        this.status = 0;
    }

    public SelectVo(String label, String value, Integer status) {
        super();
        this.label = label;
        this.value = value;
        this.status = status;
    }
}
