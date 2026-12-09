"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { db } from "@/lib/firebase";
import { doc, setDoc } from "firebase/firestore";

export default function CreateRoomPage() {
  const [title, setTitle] = useState("");
  const [placeName, setPlaceName] = useState("");
  const [loading, setLoading] = useState(false);
  const router = useRouter();

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;

    setLoading(true);
    const code = Math.random().toString(36).substring(2, 8).toUpperCase();
    const roomId = "room_" + code;

    const newRoom = {
      id: roomId,
      code,
      title: title.trim(),
      atMillis: Date.now() + 3600000,
      place: {
        name: placeName.trim() || "지정한 장소",
        address: "대한민국 서울특별시",
        lat: 37.5665,
        lng: 126.9780,
      },
      graceMinutes: 0,
      penalty: {
        what: "FINE",
        who: "ALL_EXCEPT_FIRST",
        how: "SPLIT",
        finePer10Min: 1000,
        fineCapWon: 10000,
        treatKind: "coffee",
        treatLabel: "커피",
        treatAgree: "SPLIT",
        treatActual: 0,
        tierPreset: "standard",
        tierPercent: [],
        presetTitle: "",
        presetRule: "",
        customTitle: "",
        customRule: "",
      },
      members: [],
      createdAtMillis: Date.now(),
      settled: false,
    };

    try {
      await setDoc(doc(db, "rooms", roomId), newRoom);
      router.push(`/room/${code}`);
    } catch (err) {
      console.error(err);
      alert("약속 생성 실패");
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="flex-1 p-6 flex flex-col">
      <div className="flex items-center mb-6">
        <button onClick={() => router.back()} className="text-sm font-bold text-muted mr-4">
          &larr; 뒤로
        </button>
        <h1 className="text-xl font-black">새 약속 만들기</h1>
      </div>

      <form onSubmit={handleCreate} className="space-y-4">
        <div className="bg-white rounded-2xl p-5 border border-line">
          <label className="block text-xs font-bold text-muted mb-1">약속 이름</label>
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="예: 강남역 모임"
            className="w-full px-4 py-3 rounded-xl border border-line focus:outline-none focus:border-ink font-bold"
            required
          />
        </div>

        <div className="bg-white rounded-2xl p-5 border border-line">
          <label className="block text-xs font-bold text-muted mb-1">만날 장소</label>
          <input
            type="text"
            value={placeName}
            onChange={(e) => setPlaceName(e.target.value)}
            placeholder="예: 스타벅스 강남점"
            className="w-full px-4 py-3 rounded-xl border border-line focus:outline-none focus:border-ink font-bold"
          />
        </div>

        <button
          type="submit"
          disabled={loading}
          className="w-full bg-accent text-white font-extrabold py-4 rounded-xl shadow hover:bg-accentInk transition text-center"
        >
          {loading ? "생성 중..." : "약속방 만들기"}
        </button>
      </form>
    </main>
  );
}
