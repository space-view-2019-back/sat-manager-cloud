package com.ht.cloud.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SelectVO {

    private String label;

    private String value;

    /**
     * 0 正常
     * 1 添加
     * 2 移除
     */
    private Integer status;

    private List<SelectVO> children = new ArrayList<>();

    public SelectVO(String label, String value) {
        super();
        this.label = label;
        this.value = value;
        this.status = 0;
    }

    public SelectVO(String label, String value, Integer status) {
        super();
        this.label = label;
        this.value = value;
        this.status = status;
    }
}
