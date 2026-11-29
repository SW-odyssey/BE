-- V8 에서 이름만 바꿔 보관한 처음 점수·지표 테이블을 지운다(#107).
-- 추천 v2 로 바뀐 뒤 읽는 코드가 없고, 이 테이블을 가리키는 외래키·뷰·함수도 없다. 백업은 남기지 않는다.
-- restrict: 그사이 이 테이블을 참조하는 객체가 생겼으면 지우지 않고 마이그레이션을 실패시킨다.
drop table
	public.cell_score_v1_archive,
	public.cell_metric_v1_archive,
	public.cell_slot_score_v1_archive,
	public.cell_slot_metric_v1_archive
restrict;
