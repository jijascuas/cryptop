#!/usr/bin/env python3
"""
CrypTop AI Crypto News Aggregator
Fetches news from trusted crypto RSS feeds (CoinDesk, Cointelegraph, The Block, Decrypt, Bitcoin Magazine),
categorizes them, and generates concise Spanish/English AI summaries using Gemini (with smart extractive fallback).
Outputs data/news.json consumed by the CrypTop Android app.
"""

import json
import os
import re
import html
from datetime import datetime, timezone
from pathlib import Path
import feedparser
import requests

SOURCES = [
    {"name": "THE BLOCK", "url": "https://www.theblock.co/rss.xml", "badgeColor": "#6366F1"},
    {"name": "CoinDesk", "url": "https://www.coindesk.com/arc/outboundfeeds/rss/", "badgeColor": "#F59E0B"},
    {"name": "COINTELEGRAPH", "url": "https://cointelegraph.com/rss", "badgeColor": "#EAB308"},
    {"name": "Decrypt", "url": "https://decrypt.co/feed", "badgeColor": "#10B981"},
    {"name": "Bitcoin Magazine", "url": "https://bitcoinmagazine.com/.rss/full/", "badgeColor": "#F97316"},
]

CATEGORIES = [
    ("Bitcoin", ["bitcoin", "btc", "satoshi", "halving", "lightning", "etf", "microstrategy", "strategy"]),
    ("Altcoins", ["ethereum", "eth", "solana", "sol", "xrp", "ripple", "cardano", "ada", "bnb", "altcoin", "memecoin", "doge", "sui", "avax"]),
    ("DeFi & Web3", ["defi", "dex", "uniswap", "aave", "staking", "yield", "layer 2", "l2", "arbitrum", "optimism", "nft", "web3", "hyperliquid", "protocol"]),
    ("Regulación", ["sec", "cftc", "regulation", "law", "court", "ban", "tax", "mica", "congress", "senate", "trump", "fed", "government", "policy", "compliance", "401(k)"]),
    ("Macro & Mercado", ["market", "inflation", "cpi", "interest rate", "treasury", "liquidation", "whale", "bull", "bear", "rally", "crash", "wall street", "institutional", "macro"]),
]

def clean_html(raw: str) -> str:
    text = re.sub(r"<[^>]+>", " ", raw or "")
    text = html.unescape(text)
    return re.sub(r"\s+", " ", text).strip()

def extract_image(entry) -> str:
    if hasattr(entry, "media_content") and entry.media_content:
        url = entry.media_content[0].get("url", "")
        if url:
            return url
    if hasattr(entry, "media_thumbnail") and entry.media_thumbnail:
        url = entry.media_thumbnail[0].get("url", "")
        if url:
            return url
    for link in getattr(entry, "links", []):
        if str(link.get("type", "")).startswith("image/"):
            return link.get("href", "")
    summary_raw = getattr(entry, "summary", "")
    m = re.search(r'<img[^>]+src="([^"]+)"', summary_raw)
    return m.group(1) if m else ""

def classify_category(title: str, summary: str) -> str:
    blob = f"{title} {summary}".lower()
    best_cat = "Macro & Mercado"
    best_hits = 0
    for cat, keywords in CATEGORIES:
        hits = sum(1 for kw in keywords if kw in blob)
        if hits > best_hits:
            best_hits = hits
            best_cat = cat
    return best_cat

def detect_sentiment(title: str, summary: str) -> str:
    blob = f"{title} {summary}".lower()
    bull_words = ["surge", "rally", "bull", "record", "approve", "launch", "growth", "adoption", "soar", "gain", "breakout", "inflow", "upgrade", "partnership"]
    bear_words = ["crash", "drop", "plunge", "hack", "ban", "sue", "lawsuit", "liquidation", "bear", "fall", "exploit", "outflow", "fear", "warning", "collapse"]
    b = sum(1 for w in bull_words if w in blob)
    s = sum(1 for w in bear_words if w in blob)
    if b > s:
        return "BULLISH"
    if s > b:
        return "BEARISH"
    return "NEUTRAL"

def summarize_with_gemini(articles: list) -> dict | None:
    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        return None
    try:
        from google import genai
        client = genai.Client(api_key=api_key)
        compact = [
            {"id": a["id"], "source": a["source"], "title": a["title"], "snippet": a["rawSummary"][:260]}
            for a in articles[:25]
        ]
        prompt = (
            "Eres un analista cripto institucional. Analiza estas noticias recientes de fuentes confiables y devuelve "
            "SOLO un JSON válido con esta estructura:\n"
            "{\n"
            '  "dailyBrief": "Resumen ejecutivo en español (3-4 frases) de los eventos cripto más relevantes de las últimas 24h.",\n'
            '  "marketMood": "ALCISTA | BAJISTA | NEUTRAL",\n'
            '  "items": [\n'
            '    {"id": "...", "aiSummaryEs": "Resumen claro en español de 2 frases enfocado en el impacto al mercado.", "category": "Bitcoin|Altcoins|DeFi & Web3|Regulación|Macro & Mercado", "sentiment": "BULLISH|BEARISH|NEUTRAL", "impact": "ALTO|MEDIO|BAJO"}\n'
            "  ]\n"
            "}\n"
            f"Noticias:\n{json.dumps(compact, ensure_ascii=False)}"
        )
        resp = client.models.generate_content(model="gemini-2.5-flash", contents=prompt)
        text = resp.text.strip()
        text = re.sub(r"^```json\s*|\s*```$", "", text, flags=re.MULTILINE).strip()
        return json.loads(text)
    except Exception as e:
        print(f"[WARN] Gemini summarization skipped: {e}")
        return None

def main():
    articles = []
    seen_titles = set()
    now_iso = datetime.now(timezone.utc).isoformat()

    for src in SOURCES:
        try:
            resp = requests.get(src["url"], timeout=15, headers={"User-Agent": "CrypTopBot/1.0"})
            feed = feedparser.parse(resp.content)
            for entry in feed.entries[:8]:
                title = clean_html(getattr(entry, "title", ""))
                if not title or title.lower() in seen_titles:
                    continue
                seen_titles.add(title.lower())
                raw_summary = clean_html(getattr(entry, "summary", "") or getattr(entry, "description", ""))
                link = getattr(entry, "link", "")
                published = getattr(entry, "published", now_iso)
                image_url = extract_image(entry)
                cat = classify_category(title, raw_summary)
                sentiment = detect_sentiment(title, raw_summary)
                articles.append({
                    "id": f"news_{len(articles)+1}",
                    "title": title,
                    "rawSummary": raw_summary[:320],
                    "summary": raw_summary[:220] + ("..." if len(raw_summary) > 220 else ""),
                    "source": src["name"],
                    "sourceColor": src["badgeColor"],
                    "category": cat,
                    "sentiment": sentiment,
                    "impact": "ALTO" if any(k in title.lower() for k in ["sec", "fed", "etf", "bitcoin", "liquidation", "hack", "blackrock"]) else "MEDIO",
                    "url": link,
                    "imageUrl": image_url,
                    "publishedAt": published,
                })
        except Exception as e:
            print(f"[WARN] Failed source {src['name']}: {e}")

    ai_result = summarize_with_gemini(articles)
    daily_brief = (
        "Resumen diario automático de las principales fuentes cripto (The Block, CoinDesk, Cointelegraph y Decrypt). "
        "Se destacan movimientos institucionales en Bitcoin, actualizaciones de ecosistemas Layer 1/DeFi y novedades regulatorias clave."
    )
    market_mood = "NEUTRAL"

    if ai_result:
        daily_brief = ai_result.get("dailyBrief", daily_brief)
        market_mood = ai_result.get("marketMood", market_mood)
        ai_map = {item["id"]: item for item in ai_result.get("items", []) if "id" in item}
        for art in articles:
            if art["id"] in ai_map:
                enriched = ai_map[art["id"]]
                art["summary"] = enriched.get("aiSummaryEs", art["summary"])
                art["category"] = enriched.get("category", art["category"])
                art["sentiment"] = enriched.get("sentiment", art["sentiment"])
                art["impact"] = enriched.get("impact", art["impact"])

    for art in articles:
        art.pop("rawSummary", None)

    out_path = Path("data/news.json")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "updatedAt": now_iso,
        "dailyBrief": daily_brief,
        "marketMood": market_mood,
        "categories": ["Todas", "Bitcoin", "Altcoins", "DeFi & Web3", "Regulación", "Macro & Mercado"],
        "articles": articles[:30],
    }
    out_path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Wrote {len(payload['articles'])} articles to {out_path}")

if __name__ == "__main__":
    main()
