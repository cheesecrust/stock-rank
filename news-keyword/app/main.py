#!/usr/bin/env python3
"""
뉴스 키워드 추출 FastAPI 애플리케이션
기간별 기업 키워드 추출 서비스를 제공합니다.
"""

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from datetime import datetime
import logging
import os
from typing import Optional, Dict, List
from contextlib import asynccontextmanager
from keyword_extractor import KeywordExtractor
from batch_manager import get_batch_manager, TaskStatus

# 로깅 설정
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

class KeywordRequest(BaseModel):
    """키워드 추출 요청 모델"""
    company_name: str  # 기업명 (예: "삼성전자")
    start_date: str    # 시작 날짜 (YYYYMMDD 형식, 예: "20200901")
    end_date: str      # 종료 날짜 (YYYYMMDD 형식, 예: "20200903")
    top_keywords: Optional[int] = 20  # 상위 키워드 개수 (기본값: 20)
    use_ai_filter: Optional[bool] = True  # AI 필터링 사용 여부 (기본값: True)

class BatchKeywordRequest(BaseModel):
    """배치 키워드 추출 요청 모델"""
    company_name: str  # 기업명 (예: "삼성전자")
    start_date: str    # 시작 날짜 (YYYYMMDD 형식, 예: "20200901")
    end_date: str      # 종료 날짜 (YYYYMMDD 형식, 예: "20200903")
    top_keywords: Optional[int] = 20  # 상위 키워드 개수 (기본값: 20)

class BatchSubmitResponse(BaseModel):
    """배치 요청 제출 응답 모델"""
    task_id: str
    message: str
    estimated_wait_time_seconds: int

class KeywordResponse(BaseModel):
    """키워드 추출 응답 모델"""
    company_name: str
    period: str
    total_news_count: int
    keywords: Dict[str, int]  # {"키워드": 빈도수, ...}
    top_keywords: List[str]
    message: str
    ai_filtered: Optional[bool] = False  # AI 필터링 적용 여부
    ai_analysis: Optional[str] = ""  # AI 분석 결과
    original_keyword_count: Optional[int] = 0  # 원본 키워드 개수
    filtered_keyword_count: Optional[int] = 0  # 필터링된 키워드 개수

class TaskResultResponse(BaseModel):
    """작업 결과 응답 모델"""
    task_id: str
    status: str  # pending, processing, completed, failed
    result: Optional[KeywordResponse] = None
    error_message: Optional[str] = None
    created_at: Optional[str] = None
    completed_at: Optional[str] = None

class BatchStatsResponse(BaseModel):
    """배치 처리 통계 응답 모델"""
    total_requests: int
    total_batches: int
    total_tokens_saved: int
    average_batch_size: float
    pending_requests: int
    stored_results: int
    is_running: bool

# 키워드 추출기 인스턴스
keyword_extractor = KeywordExtractor()

@asynccontextmanager
async def lifespan(app: FastAPI):
    """앱 생명주기 관리"""
    # 시작 시
    logger.info("FastAPI 애플리케이션이 시작되었습니다.")
    
    # 배치 매니저 시작
    batch_manager = get_batch_manager()
    await batch_manager.start()
    logger.info("배치 처리 매니저가 시작되었습니다.")
    
    yield
    
    # 종료 시
    await batch_manager.stop()
    keyword_extractor.cleanup()
    logger.info("FastAPI 애플리케이션이 종료되었습니다.")

app = FastAPI(
    title="뉴스 키워드 추출 API",
    description="기간별 기업의 키워드 추출을 위한 FastAPI 서비스",
    version="1.0.0",
    lifespan=lifespan
)

@app.get("/")
async def root():
    """루트 엔드포인트"""
    return {
        "message": "뉴스 키워드 추출 API에 오신 것을 환영합니다!",
        "version": "1.0.0",
        "endpoints": {
            "키워드 추출 (즉시)": "/extract-keywords",
            "배치 키워드 추출 (토큰 절약)": "/extract-keywords-batch",
            "작업 결과 조회": "/task/{task_id}/result",
            "배치 처리 통계": "/batch/stats",
            "API 문서": "/docs",
            "헬스체크": "/health"
        },
        "features": {
            "즉시 키워드 추출": "기존 방식 - 즉시 응답",
            "배치 키워드 추출": "토큰 절약을 위한 배치 처리",
            "AI 스마트 필터링": "OpenAI를 활용한 주가 관련 키워드 필터링",
            "키워드 분석": "AI 기반 키워드 트렌드 분석"
        }
    }

@app.get("/health")
async def health_check():
    """헬스체크 엔드포인트"""
    return {"status": "healthy", "timestamp": datetime.now().isoformat()}

@app.post("/extract-keywords", response_model=KeywordResponse)
async def extract_keywords(request: KeywordRequest):
    """
    기업의 키워드를 추출하는 메인 엔드포인트 (AI 필터링 지원)
    
    Args:
        request: 키워드 추출 요청 (회사명, 시작일자, 종료일자, 상위 키워드 개수, AI 필터링 사용 여부)
    
    Returns:
        KeywordResponse: 추출된 키워드와 빈도수, AI 분석 결과
    
    Features:
        - 빈도수 기반 키워드 추출
        - OpenAI를 활용한 주가 관련 키워드 필터링
        - AI 기반 키워드 트렌드 분석
    
    Example:
        POST /extract-keywords
        {
            "company_name": "삼성전자",
            "start_date": "20200901", 
            "end_date": "20200903",
            "top_keywords": 20,
            "use_ai_filter": true
        }
    """
    try:
        logger.info(f"키워드 추출 요청: {request.company_name}, {request.start_date}-{request.end_date}")
        
        # 날짜 형식 검증
        try:
            datetime.strptime(request.start_date, "%Y%m%d")
            datetime.strptime(request.end_date, "%Y%m%d")
        except ValueError:
            raise HTTPException(status_code=400, detail="날짜 형식이 올바르지 않습니다. YYYYMMDD 형식을 사용해주세요.")
        
        # 키워드 추출 실행 (AI 필터링 옵션 포함)
        if request.use_ai_filter:
            result = keyword_extractor.extract_smart_keywords_from_csv(
                company_name=request.company_name,
                start_date=request.start_date,
                end_date=request.end_date,
                top_keywords=request.top_keywords,
                use_ai_filter=request.use_ai_filter
            )
        else:
            result = keyword_extractor.extract_keywords_from_csv(
                company_name=request.company_name,
                start_date=request.start_date,
                end_date=request.end_date,
                top_keywords=request.top_keywords
            )
        
        # 응답 형식에 맞게 변환 (상위 키워드만)
        top_keywords_dict = dict(list(result["keywords"].items())[:request.top_keywords])
        
        response = KeywordResponse(
            company_name=result["company_name"],
            period=result["period"],
            total_news_count=result["total_news_count"],
            keywords=top_keywords_dict,
            top_keywords=result["top_keywords"],
            message=result["message"],
            ai_filtered=result.get("ai_filtered", False),
            ai_analysis=result.get("ai_analysis", ""),
            original_keyword_count=result.get("original_keyword_count", 0),
            filtered_keyword_count=result.get("filtered_keyword_count", 0)
        )
        
        logger.info(f"키워드 추출 완료: {result['total_news_count']}개 뉴스에서 {len(result['keywords'])}개 키워드 추출")
        return response
        
    except FileNotFoundError as e:
        logger.error(f"파일을 찾을 수 없습니다: {str(e)}")
        raise HTTPException(status_code=404, detail=str(e))
    except ValueError as e:
        logger.error(f"잘못된 요청: {str(e)}")
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        logger.error(f"내부 서버 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"키워드 추출 중 오류가 발생했습니다: {str(e)}")

@app.post("/extract-keywords-batch", response_model=BatchSubmitResponse)
async def extract_keywords_batch(request: BatchKeywordRequest):
    """
    배치 키워드 추출 요청 제출 (토큰 절약)
    
    이 엔드포인트는 즉시 task_id를 반환하고, 실제 처리는 백그라운드에서 배치로 진행됩니다.
    여러 요청을 모아서 한 번에 처리하여 OpenAI API 토큰 사용량을 60-80% 절약할 수 있습니다.
    
    Args:
        request: 배치 키워드 추출 요청
    
    Returns:
        BatchSubmitResponse: task_id와 예상 대기 시간
    
    Usage:
        1. 이 엔드포인트로 요청 제출하여 task_id 받기
        2. /task/{task_id}/result 엔드포인트로 결과 조회
    """
    try:
        logger.info(f"배치 키워드 추출 요청: {request.company_name}, {request.start_date}-{request.end_date}")
        
        # 날짜 형식 검증
        try:
            datetime.strptime(request.start_date, "%Y%m%d")
            datetime.strptime(request.end_date, "%Y%m%d")
        except ValueError:
            raise HTTPException(status_code=400, detail="날짜 형식이 올바르지 않습니다. YYYYMMDD 형식을 사용해주세요.")
        
        # 기본 키워드 추출 (배치 처리 전에 수행)
        base_result = keyword_extractor.extract_keywords_from_csv(
            company_name=request.company_name,
            start_date=request.start_date,
            end_date=request.end_date,
            top_keywords=request.top_keywords * 2  # AI 필터링을 위해 더 많이 추출
        )
        
        if not base_result.get('keywords'):
            raise HTTPException(status_code=404, detail=f"'{request.company_name}'와 관련된 키워드를 찾을 수 없습니다.")
        
        # 배치 매니저에 요청 제출
        batch_manager = get_batch_manager()
        task_id = await batch_manager.submit_request(
            company_name=request.company_name,
            keywords_dict=base_result['keywords'],
            max_keywords=request.top_keywords,
            start_date=request.start_date,
            end_date=request.end_date,
            total_news_count=base_result.get('total_news_count', 0)
        )
        
        return BatchSubmitResponse(
            task_id=task_id,
            message=f"배치 처리 요청이 제출되었습니다. task_id: {task_id}",
            estimated_wait_time_seconds=batch_manager.buffer_time_ms // 1000 + 3  # 버퍼 시간 + 처리 시간
        )
        
    except HTTPException:
        raise
    except FileNotFoundError as e:
        logger.error(f"파일을 찾을 수 없습니다: {str(e)}")
        raise HTTPException(status_code=404, detail=str(e))
    except ValueError as e:
        logger.error(f"잘못된 요청: {str(e)}")
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        logger.error(f"내부 서버 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"배치 요청 제출 중 오류가 발생했습니다: {str(e)}")

@app.get("/task/{task_id}/result", response_model=TaskResultResponse)
async def get_task_result(task_id: str, wait: Optional[bool] = False):
    """
    작업 결과 조회
    
    Args:
        task_id: 작업 ID
        wait: True일 경우 작업 완료까지 대기 (최대 30초)
    
    Returns:
        TaskResultResponse: 작업 상태 및 결과
    """
    try:
        batch_manager = get_batch_manager()
        
        if wait:
            # 작업 완료까지 대기
            result = await batch_manager.wait_for_result(task_id, timeout=30.0)
        else:
            # 현재 상태만 조회
            result = await batch_manager.get_result(task_id)
        
        if not result:
            raise HTTPException(status_code=404, detail=f"작업 ID를 찾을 수 없습니다: {task_id}")
        
        # 결과 변환
        response = TaskResultResponse(
            task_id=task_id,
            status=result.status.value,
            error_message=result.error_message,
            created_at=result.task_id,  # BatchRequest에서 created_at 정보 필요시 추가
            completed_at=result.completed_at.isoformat() if result.completed_at else None
        )
        
        # 성공적으로 완료된 경우 결과 포함
        if result.status == TaskStatus.COMPLETED and result.filtered_keywords is not None:
            original_req = result.original_request
            response.result = KeywordResponse(
                company_name=original_req.company_name if original_req else "",
                period=f"{original_req.start_date}-{original_req.end_date}" if original_req else "",
                total_news_count=original_req.total_news_count if original_req else 0,
                keywords=result.filtered_keywords,
                top_keywords=result.top_keywords or [],
                message="배치 처리로 AI 필터링 완료",
                ai_filtered=True,
                ai_analysis="",
                original_keyword_count=original_req.original_keyword_count if original_req else 0,
                filtered_keyword_count=len(result.filtered_keywords)
            )
        
        return response
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"작업 결과 조회 중 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"작업 결과 조회 중 오류가 발생했습니다: {str(e)}")

@app.get("/task/{task_id}/wait", response_model=KeywordResponse)
async def wait_for_task_completion(task_id: str):
    """
    작업 완료까지 대기하고 결과 반환 (편의성 엔드포인트)
    
    Args:
        task_id: 작업 ID
    
    Returns:
        KeywordResponse: 완료된 키워드 추출 결과
    """
    try:
        batch_manager = get_batch_manager()
        result = await batch_manager.wait_for_result(task_id, timeout=30.0)
        
        if not result:
            raise HTTPException(status_code=404, detail=f"작업 ID를 찾을 수 없습니다: {task_id}")
        
        if result.status == TaskStatus.FAILED:
            raise HTTPException(status_code=500, detail=f"작업 실패: {result.error_message}")
        
        if result.status != TaskStatus.COMPLETED:
            raise HTTPException(status_code=408, detail="작업 처리 시간이 초과되었습니다.")
        
        if not result.filtered_keywords:
            raise HTTPException(status_code=500, detail="처리 결과가 비어있습니다.")
        
        # 결과 반환
        original_req = result.original_request
        return KeywordResponse(
            company_name=original_req.company_name if original_req else "",
            period=f"{original_req.start_date}-{original_req.end_date}" if original_req else "",
            total_news_count=original_req.total_news_count if original_req else 0,
            keywords=result.filtered_keywords,
            top_keywords=result.top_keywords or [],
            message="배치 처리로 AI 필터링 완료",
            ai_filtered=True,
            ai_analysis="",
            original_keyword_count=original_req.original_keyword_count if original_req else 0,
            filtered_keyword_count=len(result.filtered_keywords)
        )
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"작업 대기 중 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"작업 대기 중 오류가 발생했습니다: {str(e)}")

@app.get("/batch/stats", response_model=BatchStatsResponse)
async def get_batch_stats():
    """
    배치 처리 통계 조회
    
    Returns:
        BatchStatsResponse: 배치 처리 통계 정보
    """
    try:
        batch_manager = get_batch_manager()
        stats = batch_manager.get_stats()
        
        return BatchStatsResponse(**stats)
        
    except Exception as e:
        logger.error(f"통계 조회 중 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"통계 조회 중 오류가 발생했습니다: {str(e)}")

@app.post("/batch/cleanup")
async def cleanup_old_results(max_age_hours: Optional[int] = 24):
    """
    오래된 작업 결과 정리
    
    Args:
        max_age_hours: 정리할 결과의 최대 보관 시간 (시간 단위)
    
    Returns:
        dict: 정리 결과
    """
    try:
        batch_manager = get_batch_manager()
        await batch_manager.cleanup_old_results(max_age_hours)
        
        return {
            "message": f"{max_age_hours}시간 이상 된 결과를 정리했습니다.",
            "max_age_hours": max_age_hours
        }
        
    except Exception as e:
        logger.error(f"결과 정리 중 오류: {str(e)}")
        raise HTTPException(status_code=500, detail=f"결과 정리 중 오류가 발생했습니다: {str(e)}")

if __name__ == "__main__":
    import uvicorn
    print("🚀 뉴스 키워드 추출 API 서버를 시작합니다...")
    print("📊 API 문서: http://localhost:8000/docs")
    print("💓 헬스체크: http://localhost:8000/health") 
    print("🤖 AI 스마트 필터링 지원")
    print("⚡ 배치 처리로 토큰 절약 (60-80% 절약 가능)")
    print("📈 배치 통계: http://localhost:8000/batch/stats")
    print("⏹️  Ctrl+C를 눌러 서버를 종료할 수 있습니다.")
    
    uvicorn.run(
        app, 
        host="0.0.0.0", 
        port=8000,
        log_level="info"
    )