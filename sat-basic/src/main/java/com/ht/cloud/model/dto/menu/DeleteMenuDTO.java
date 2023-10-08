package com.ht.cloud.model.dto.menu;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Range;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeleteMenuDTO {


    /**
     * 主键-雪花算法
     */
    @NotNull(message = "ID不能为空")
    private Long id;

    /**
     * 父级ID
     */
    @NotNull(message = "type不能为空")
    @Range(min = 1, max = 3, message = "【1,2】菜单;【3】资源")
    private Integer type;

}
