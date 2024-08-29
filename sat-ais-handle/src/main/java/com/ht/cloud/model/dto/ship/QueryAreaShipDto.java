package com.ht.cloud.model.dto.ship;

import com.ht.cloud.utils.JacksonUtil;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@Data
@NoArgsConstructor
public class QueryAreaShipDto {
    /**
     * 左下
     */
    @NotEmpty
    private List<Double> ldPoint;

    /**
     * 右上
     */
    @NotEmpty
    private List<Double> ruPoint;

    /**
     * 层级
     */
    @NotNull
    @Min(value = 2)
    @Max(value = 18)
    private Integer zoom;

    private Integer randPoint;


    public static void main(String[] args) {

        QueryAreaShipDto queryAreaShipDto = new QueryAreaShipDto();
        queryAreaShipDto.setLdPoint(Arrays.asList(1.0, 2.0));
        queryAreaShipDto.setRuPoint(Arrays.asList(1.0, 2.0));
        queryAreaShipDto.setZoom(3);

        System.out.println(JacksonUtil.toJsonString(queryAreaShipDto));

    }

}
