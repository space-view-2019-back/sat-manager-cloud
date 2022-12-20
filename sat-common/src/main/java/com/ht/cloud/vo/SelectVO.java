package com.ht.cloud.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SelectVO {

    private String label;

    private String value;

    private List<SelectVO> children = new ArrayList<>();

    public SelectVO(String label, String value) {
        super();
        this.label = label;
        this.value = value;
    }

}
