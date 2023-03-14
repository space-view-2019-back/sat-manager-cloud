package com.ht.cloud.dto.ins;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BatchSaveInsDTO {
    /**
     * 指令内容
     */
    @NotEmpty(message = "指令列表不能为空")
    private List<ImportInsExcelDTO> dataList;

    @NotNull(message = "卫星ID不能为空")
    private Long satelliteId;
}
