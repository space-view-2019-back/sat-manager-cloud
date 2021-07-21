package com.ht.cloud.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
public class ResponseInfoBO implements Serializable {
    private Boolean status;
    private String description;
    private List<ClientData> data;
}
