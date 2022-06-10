 package com.ht.cloud.vo;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
 public class SelectVo {
    
    private String label;
    
    private String value;
    
    private List<SelectVo> children = new ArrayList<>();

    public SelectVo(String label, String value) {
        super();
        this.label = label;
        this.value = value;
    }

}
