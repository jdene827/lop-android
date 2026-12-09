import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "LOP - Last One Pays",
  description: "선착순 정산 및 위치 공유 서비스",
  manifest: "/manifest.json",
  appleWebApp: {
    capable: true,
    statusBarStyle: "default",
    title: "LOP",
  },
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="ko">
      <body className="bg-[#F2F4EE] text-[#17170F] antialiased max-w-md mx-auto min-h-screen flex flex-col shadow-xl">
        {children}
      </body>
    </html>
  );
}
