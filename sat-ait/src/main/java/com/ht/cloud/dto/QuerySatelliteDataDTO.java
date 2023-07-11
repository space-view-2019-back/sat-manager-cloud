package com.ht.cloud.dto;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import java.io.Serializable;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
public class QuerySatelliteDataDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotEmpty(message = "卫星ID必传")
    private List<String>  satelliteIdList;

}
