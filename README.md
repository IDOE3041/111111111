# Entity Mosaic

마인크래프트 26.3용 Fabric 클라이언트 모드입니다. 엔티티와 블록 엔티티(상자 등)를 모자이크 처리합니다.

- **N** 키: 켜기/끄기 (설정 > 조작에서 변경 가능)
- 설정 파일: `config/entity_mosaic.properties` (게임을 끈 상태에서 수정)
  - `size`: 모자이크 칸 크기(픽셀, 기본 12)
  - `entities`, `blockEntities`: 대상별 켜기/끄기
- 필요한 것: Fabric Loader, Fabric API

## 제한
- 대상의 외곽선이 아니라 대상을 감싼 사각형 영역을 모자이크합니다.
- 벽에 일부만 가려진 대상은 사각형이 벽 일부도 덮습니다.
- 파티클과 손은 처리하지 않습니다.
