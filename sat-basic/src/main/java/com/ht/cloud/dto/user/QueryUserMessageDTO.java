package com.ht.cloud.dto.user;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.enums.MessageTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryUserMessageDTO{

    @NotNull(message = "消息类型")
    private MessageTypeEnum msgType;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private LocalDateTime startTime;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private LocalDateTime endTime;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Long userId;

}
