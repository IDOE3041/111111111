package com.idoe.mosaic;

import java.util.UUID;

/** 렌더 상태가 어느 엔티티의 것인지 기억합니다. */
public interface EntityId {
	UUID entityMosaic$id();

	void entityMosaic$setId(UUID id);
}
