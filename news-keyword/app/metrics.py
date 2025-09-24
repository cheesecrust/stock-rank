import os
import socket
import time
from urllib import request, parse
from typing import Dict, Optional


def _get_pushgateway_addr() -> str:
    # 컨테이너에서 호스트 Pushgateway 접근을 위해 기본값을 host.docker.internal 사용
    return os.getenv("PUSHGATEWAY_ADDR", "http://host.docker.internal:9092")


def push_gauge(metric_name: str, value: float, job: str = "keyword_api", labels: Optional[Dict] = None, grouping: Optional[Dict] = None) -> None:
    """Prometheus Pushgateway에 게이지 메트릭을 푸시합니다.

    Args:
        metric_name: 메트릭 이름 (예: pandas_s3_read_time_seconds)
        value: 메트릭 값 (float, seconds)
        job: 잡 이름 (기본: keyword_api)
        labels: 메트릭 라벨 (라인 내 라벨)
        grouping: Pushgateway grouping key (URL path 라벨)
    """
    try:
        addr = _get_pushgateway_addr().rstrip("/")
        instance = socket.gethostname()

        grouping = grouping or {}
        grouping_path = f"/metrics/job/{parse.quote(job)}"
        # instance는 기본 grouping key로 추가
        grouping["instance"] = grouping.get("instance", instance)
        for k, v in grouping.items():
            grouping_path += f"/{parse.quote(k)}/{parse.quote(str(v))}"

        labels = labels or {}
        # 텍스트 포맷 바디 구성
        label_str = ""
        if labels:
            pairs = []
            for k, v in labels.items():
                # 백슬래시와 따옴표 이스케이프 처리
                escaped_value = str(v).replace("\\", "\\\\").replace('"', '\\"')
                pairs.append(f'{k}="{escaped_value}"')
            label_str = "{" + ",".join(pairs) + "}"

        body = (
            f"# TYPE {metric_name} gauge\n"
            f"{metric_name}{label_str} {float(value)}\n"
        ).encode("utf-8")

        req = request.Request(url=f"{addr}{grouping_path}", data=body, method="POST")
        req.add_header("Content-Type", "text/plain; version=0.0.4")
        with request.urlopen(req, timeout=5) as resp:  # noqa: F841
            pass
    except Exception:
        # 모니터링 실패는 본 기능에 영향 주지 않도록 무시
        return


class Timer:
    """간단한 컨텍스트 타이머."""

    def __init__(self):
        self._start = 0.0
        self.elapsed = 0.0

    def __enter__(self):
        self._start = time.perf_counter()
        return self

    def __exit__(self, exc_type, exc, tb):
        self.elapsed = time.perf_counter() - self._start
        return False


