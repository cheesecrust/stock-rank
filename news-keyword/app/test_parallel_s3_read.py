#!/usr/bin/env python3
"""
Pandas 병렬 CSV 로딩 및 Spark 통합 read 테스트용 스크립트
환경 변수로 기간/회사/워커 수를 조정할 수 있습니다.
"""

import os
import time
from keyword_extractor import KeywordExtractor


def run_benchmark():
    company = os.getenv('TEST_COMPANY', '삼성전자')
    start = os.getenv('TEST_START_DATE', '20200101')
    end = os.getenv('TEST_END_DATE', '20200131')
    topk = int(os.getenv('TEST_TOPK', '20'))

    # 병렬/연결 설정 기본값
    os.environ.setdefault('PANDAS_CSV_MAX_WORKERS', '32')
    os.environ.setdefault('S3_MAX_POOL_CONNECTIONS', '64')
    os.environ.setdefault('S3_MAX_RETRY_ATTEMPTS', '5')

    print("=== S3 병렬 CSV 읽기 벤치마크 ===")
    print(f"회사: {company}, 기간: {start}-{end}, TOPK: {topk}")
    print(f"PANDAS_CSV_MAX_WORKERS={os.getenv('PANDAS_CSV_MAX_WORKERS')}")
    print(f"S3_MAX_POOL_CONNECTIONS={os.getenv('S3_MAX_POOL_CONNECTIONS')}")

    extractor = KeywordExtractor()
    t0 = time.time()
    result = extractor.extract_keywords_from_csv(company, start, end, topk)
    t1 = time.time()

    print(f"소요 시간: {t1 - t0:.2f}s")
    print(f"뉴스 수: {result.get('total_news_count')} | 키워드 수: {len(result.get('keywords', {}))}")
    print(f"메시지: {result.get('message')}")


if __name__ == '__main__':
    run_benchmark()


