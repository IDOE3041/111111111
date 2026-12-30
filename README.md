# Entity Mosaic

마인크래프트 26.3용 Fabric 클라이언트 모드입니다. 엔티티, 블록 엔티티(상자 등), 파티클, 손을 모자이크 처리합니다.

- **N** 키: 켜기/끄기 (설정 > 조작에서 변경 가능)
- 설정 파일: `config/entity_mosaic.properties` (게임을 끈 상태에서 수정)
  - `size`: 모자이크 칸 크기(픽셀, 기본 12)
  - `nameTags`: 이름표 모자이크 (기본 true, 서버의 홀로그램 글자도 포함)
  - `entities`, `blockEntities`: 대상별 켜기/끄기
- 필요한 것: Fabric Loader, Fabric API

## 참고
- 원본 셰이더처럼 대상의 모양대로 모자이크합니다.
- `particles`, `hand` 설정으로 파티클과 손도 켜고 끌 수 있습니다.
- 모양을 얻기 위해 대상을 한 번 더 그리므로 프레임이 떨어질 수 있습니다.
