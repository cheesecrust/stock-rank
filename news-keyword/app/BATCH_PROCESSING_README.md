# 배치 처리 기능 - 토큰 절약 가이드

## 개요

배치 처리 기능은 OpenAI API 토큰 사용량을 **60-80% 절약**할 수 있는 새로운 키워드 추출 방식입니다. 여러 요청을 모아서 한 번에 처리하여 API 호출 횟수를 줄입니다.

## 주요 기능

### 🔄 기존 방식 vs 배치 방식

| 구분 | 기존 방식 | 배치 방식 |
|------|-----------|-----------|
| **API 호출** | 요청 1개 = API 1회 호출 | 요청 3-5개 = API 1회 호출 |
| **응답 시간** | 즉시 (5-10초) | 지연 (5-15초) |
| **토큰 절약** | 0% | 60-80% |
| **사용법** | 동기식 | 비동기식 (task_id 기반) |

### ⚡ 토큰 절약 원리

```
기존 방식:
요청1 → OpenAI API 호출1 (500 tokens)
요청2 → OpenAI API 호출2 (500 tokens)  
요청3 → OpenAI API 호출3 (500 tokens)
총 1,500 tokens

배치 방식:
요청1,2,3 → OpenAI API 호출1 (600 tokens)
총 600 tokens (60% 절약!)
```

## API 엔드포인트

### 1. 즉시 처리 (기존 방식)
```http
POST /extract-keywords
```

### 2. 배치 처리 (토큰 절약)
```http
POST /extract-keywords-batch
GET /task/{task_id}/result
GET /task/{task_id}/wait
```

### 3. 관리 기능
```http
GET /batch/stats
POST /batch/cleanup
```

## 사용법

### 기본 사용법

#### 1단계: 배치 요청 제출
```python
import requests

# 배치 요청 제출
response = requests.post("http://localhost:8000/extract-keywords-batch", json={
    "company_name": "삼성전자",
    "start_date": "20200901",
    "end_date": "20200903",
    "top_keywords": 20
})

result = response.json()
task_id = result["task_id"]  # 작업 ID 받기
print(f"Task ID: {task_id}")
```

#### 2단계: 결과 조회
```python
# 방법 1: 즉시 결과 조회 (대기하지 않음)
response = requests.get(f"http://localhost:8000/task/{task_id}/result")
result = response.json()

if result["status"] == "completed":
    keywords = result["result"]["keywords"]
    print("완료!", keywords)
elif result["status"] == "pending":
    print("아직 처리 중...")

# 방법 2: 완료까지 대기 (편의성)
response = requests.get(f"http://localhost:8000/task/{task_id}/wait")
keywords = response.json()["keywords"]
print("완료!", keywords)
```

### 다중 요청 처리 예제

```python
import requests
import time

companies = [
    {"company_name": "삼성전자", "start_date": "20200901", "end_date": "20200903"},
    {"company_name": "LG전자", "start_date": "20200901", "end_date": "20200903"},
    {"company_name": "SK하이닉스", "start_date": "20200901", "end_date": "20200903"}
]

# 1. 모든 요청 동시 제출
task_ids = []
for company in companies:
    response = requests.post("http://localhost:8000/extract-keywords-batch", json={
        **company,
        "top_keywords": 15
    })
    task_id = response.json()["task_id"]
    task_ids.append((task_id, company["company_name"]))

# 2. 결과 수집
results = {}
for task_id, company_name in task_ids:
    response = requests.get(f"http://localhost:8000/task/{task_id}/wait")
    if response.status_code == 200:
        results[company_name] = response.json()["keywords"]

print("모든 결과:", results)
```

## 설정 옵션

### 배치 매니저 설정

`batch_manager.py`에서 다음 설정을 조정할 수 있습니다:

```python
BatchKeywordManager(
    buffer_time_ms=5000,        # 버퍼 대기 시간 (5초)
    max_batch_size=5,           # 최대 배치 크기
    max_tokens_per_batch=3000   # 배치당 최대 토큰
)
```

### 설정 가이드

| 설정 | 기본값 | 설명 | 권장값 |
|------|--------|------|--------|
| `buffer_time_ms` | 5000 | 요청을 모으는 대기 시간 | 3000-8000 |
| `max_batch_size` | 5 | 한 번에 처리할 최대 요청 수 | 3-7 |
| `max_tokens_per_batch` | 3000 | 배치당 최대 토큰 수 | 2000-4000 |

## 모니터링

### 배치 처리 통계 확인

```python
response = requests.get("http://localhost:8000/batch/stats")
stats = response.json()

print(f"총 요청 수: {stats['total_requests']}")
print(f"총 배치 수: {stats['total_batches']}")
print(f"평균 배치 크기: {stats['average_batch_size']}")
print(f"대기 중인 요청: {stats['pending_requests']}")
```

### 결과 정리

```python
# 24시간 이상 된 결과 정리
response = requests.post("http://localhost:8000/batch/cleanup", json={
    "max_age_hours": 24
})
```

## 언제 사용할까?

### 배치 처리 추천 상황
- ✅ 여러 기업의 키워드를 동시에 추출할 때
- ✅ 토큰 비용을 절약하고 싶을 때  
- ✅ 5-10초 정도의 지연이 문제없을 때
- ✅ 대량 처리나 배치 작업 시

### 즉시 처리 추천 상황
- ✅ 단일 기업의 키워드만 필요할 때
- ✅ 즉시 결과가 필요할 때
- ✅ 실시간 상호작용이 중요할 때

## 테스트

제공된 테스트 스크립트로 성능을 확인할 수 있습니다:

```bash
cd news-keyword/app

# 서버 시작
python main.py &

# 테스트 실행
python batch_example.py
```

### 예상 결과

```
🔍 성능 비교 분석
==================================================
  • 즉시 처리 (1개): 8.5초
  • 배치 처리 (3개): 12.3초
  • 예상 즉시 처리 시간 (3개): 25.5초
  • 절약된 시간: 13.2초
  • 시간 절약률: 51.8%
  • 예상 토큰 절약률: 60-80%
```

## 주의사항

1. **응답 지연**: 배치 처리는 버퍼 시간만큼 지연됩니다
2. **메모리 사용**: 결과가 메모리에 저장되므로 주기적 정리 필요
3. **API 키 필요**: OpenAI API 키가 없으면 개별 처리로 폴백됩니다
4. **에러 처리**: 배치 중 일부 실패 시 해당 요청만 실패 처리됩니다

## 문제 해결

### 자주 발생하는 문제

1. **"OpenAI API 키가 설정되지 않았습니다"**
   - `.env` 파일에 `OPENAI_API_KEY` 설정 확인

2. **"작업 ID를 찾을 수 없습니다"**
   - task_id가 올바른지 확인
   - 결과가 만료되었을 수 있음 (24시간 후 자동 삭제)

3. **"작업 처리 시간이 초과되었습니다"**
   - 서버 부하 또는 OpenAI API 지연
   - 나중에 다시 시도

4. **배치 처리가 너무 느림**
   - `buffer_time_ms` 값을 줄여보세요
   - `max_batch_size`를 늘려보세요

## 향후 개선 계획

- [ ] Redis를 이용한 영구 저장소 지원
- [ ] 웹소켓 기반 실시간 알림
- [ ] 배치 우선순위 설정
- [ ] 동적 배치 크기 조정
- [ ] 상세한 토큰 사용량 추적

---

💡 **팁**: 개발 환경에서는 즉시 처리를, 프로덕션에서는 배치 처리를 사용하는 것을 권장합니다.
