-- V8 에서 이름만 바꿔 보관한 처음 점수·지표 테이블을 지운다(#107).
-- 추천 v2 로 바뀐 뒤 읽는 코드가 없고, 이 테이블을 가리키는 외래키·뷰·함수도 없다. 백업은 남기지 않는다.
-- store_badge(공식 노포 배지)도 서비스에서 쓰지 않기로 해서 함께 지운다. BE 는 읽지 않았고,
-- 이 테이블을 채우던 분석 load_v3.sql 은 V16 에서 지운 테이블도 쓰고 있어 이미 운영에 쓸 수 없다.
-- restrict: 그사이 이 테이블을 참조하는 객체가 생겼으면 지우지 않고 마이그레이션을 실패시킨다.
drop table
	public.cell_score_v1_archive,
	public.cell_metric_v1_archive,
	public.cell_slot_score_v1_archive,
	public.cell_slot_metric_v1_archive,
	public.store_badge
restrict;
