package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.SUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUserInfo {

	private Long id;

	private String username;

	public static LoginUserInfo userInfo(SUser user) {
		return new LoginUserInfo(user.getId(), user.getUsername());
	}

}
