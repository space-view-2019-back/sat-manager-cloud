package com.ht.cloud.model.dto.ins;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportInsGroupExcelDTO {

    /**
     * 分组
     */
    @NotBlank(message = "指令分组不能为空")
    private String groupName;

    @NotEmpty(message = "指令列表不能为空")
    private List<ImportInsExcelDTO> insList;

    public ImportInsGroupExcelDTO(String groupName) {
        this.groupName = groupName;
    }
}
