"TypeValue";
"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";

export default function HomePage() {
  const [code, setCode] = useState("");
  const router = useRouter();

  const handleJoin = (e: React.FormEvent) => {
    e.preventDefault();
    if (code.trim()) {
      router.push(`/room/${code.trim().toUpperCase()}`);
    }
  };

  return (
    <main className="flex-1 p-6 flex flex-col justify-between">
      <div>
        <div className="flex justify-between items-center mb-8">
          <h1 className="text-2xl font-black tracking-tight">🏁 LOP</h1>
          <span className="text-xs bg-accent/10 text-accent font-bold px-3 py-1 rounded-full">
            Web Client v0.0.6
          </span>
        </div>

        <div className="bg-white rounded-2xl p-6 shadow-sm border border-line mb-6">
          <h2 className="text-lg font-extrabold mb-2">초대 코드로 참여하기</h2>
          <p className="text-xs text-muted mb-4">친구에게 받은 6자리 초대 코드를 입력해 약속방에 입장하세요.</p>
          <form onSubmit={handleJoin} className="flex gap-2">
            <input
              type="text"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="예: A3K9X2"
              maxLength={6}
              className="flex-1 px-4 py-3 rounded-xl border border-line focus:outline-none focus:border-ink font-bold uppercase tracking-widest text-center"
            />
            <button
              type="submit"
              className="bg-ink text-white font-bold px-6 py-3 rounded-xl hover:bg-ink2 transition"
            >
              입장
            </button>
          </form>
        </div>

        <div className="bg-accentSoft rounded-2xl p-6 shadow-sm mb-6 flex justify-between items-center">
          <div>
            <h3 className="text-sm font-extrabold text-accentInk mb-1">새 약속방 만들기</h3>
            <p className="text-xs text-muted">선착순 정산과 위치 공유 모임을 생성하세요.</p>
          </div>
          <button
            onClick={() => router.push("/create")}
            className="bg-accent text-white font-bold px-5 py-3 rounded-xl shadow hover:bg-accentInk transition text-sm"
          >
            만들기
          </button>
        </div>
      </div>

      <footer className="text-center text-xs text-muted py-4">
        &copy; LOP - Last One Pays. All rights reserved.
      </footer>
    </main>
  );
}
