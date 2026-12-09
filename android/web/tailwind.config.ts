import type { Config } from "tailwindcss";

const config: Config = {
  content: [
    "./src/pages/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/components/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/app/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      colors: {
        bg: "#F2F4EE",
        cardWhite: "#FFFFFF",
        ink: "#17170F",
        ink2: "#555548",
        muted: "#8A8A7A",
        line: "#E2E5DC",
        lineSoft: "#ECEFE6",
        accent: "#FF5722",
        accentInk: "#D84315",
        accentSoft: "#FFCCBC",
      },
    },
  },
  plugins: [],
};
export default config;
