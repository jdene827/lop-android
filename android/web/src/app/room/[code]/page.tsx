"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { db } from "@/lib/firebase";
import { collection, query, where, getDocs } from "firebase/firestore";
import { Room } from "@/types/room";

export default function RoomPage() {
  const params = useParams();
  const code = params.code as string;
  const [room, setRoom] = useState<Room | null>(null);
  const [loading, setLoading] = useState(true);
  const router = useRouter();

  useEffect(() => {
    async function fetchRoom() {
      if (!code) return;
      try {
        const q = query(collection(db, "rooms"), where("code", "==", code));
        const snapshot = await getDocs(q);
        if (!snapshot.empty) {
          setRoom(snapshot.docs[0].data() as Room);
        }
      } catch (err) {
        console.error(err);
      } finally {
        setLoading(false);
      }
    }
    fetchRoom();
  }, [code]);

  if (loading) {
    return <div className="flex-1 flex items-center justify-center font-bold text-muted">불러오는 중...</div>;
  }

  if (!room) {
    return (
      <div className="flex-1 p-6 flex flex-col items-center justify-center text-center">
        <h2 className="text-lg font-black mb-2">약속방을 찾을 수 없어요</h2>
        <p className="text-xs text-muted mb-6">초대 코드를 다시 확인해 주세요.</p>
        <button onClick={() => router.push("/")} className="bg-ink text-white font-bold px-6 py-3 rounded-xl">
          홈으로 가기
        </button>
      </div>
    );
  }

  return (
    <main className="flex-1 p-6 flex flex-col">
      <div className="flex items-center justify-between mb-6">
        <button onClick={() => router.push("/")} className="text-sm font-bold text-muted">
          &larr; 홈
        </button>
        <span className="text-xs bg-line px-3 py-1 rounded-full font-bold">코드: {room.code}</span>
      </div>

      <div className="bg-white rounded-2xl p-6 shadow-sm border border-line mb-6">
        <h1 className="text-xl font-black mb-2">{room.title}</h1>
        <p className="text-xs text-muted mb-4">📍 {room.place.name}</p>
        <div className="flex gap-2">
          <span className="bg-accentSoft text-accentInk text-xs font-bold px-3 py-1.5 rounded-lg">
            벌칙: {room.penalty.what}
          </span>
        </div>
      </div>

      <div className="bg-white rounded-2xl p-6 shadow-sm border border-line flex-1">
        <h2 className="text-sm font-extrabold mb-4">참가자 목록 ({room.members.length}명)</h2>
        {room.members.length === 0 ? (
          <p className="text-xs text-muted text-center py-8">아직 참가한 멤버가 없습니다.</p>
        ) : (
          <ul className="space-y-3">
            {room.members.map((m) => (
              <li key={m.id} className="flex justify-between items-center p-3 bg-bg rounded-xl">
                <span className="font-bold text-sm">{m.nickname}</span>
                <span className="text-xs text-muted">대기 중</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </main>
  );
}
