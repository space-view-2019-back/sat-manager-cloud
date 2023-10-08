package com.ht.cloud.model.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Data
@NoArgsConstructor
public class SelectVO {

    private String label;

    private String value;

    private String id;

    private String subId;

    private List<SelectVO> children = new ArrayList<>();

    public SelectVO(String label, String value) {
        super();
        this.label = label;
        this.value = value;
    }

    public SelectVO(String label, String value,String subId) {
        super();
        this.label = label;
        this.value = value;
        this.subId = subId;
    }

    public String getId(){
        return getValue();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SelectVO)) return false;
        SelectVO vo = (SelectVO) o;
        return Objects.equals(value, vo.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }
}
