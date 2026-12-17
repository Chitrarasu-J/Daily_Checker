/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"DM Sans"', 'system-ui', 'sans-serif'],
        display: ['"Space Grotesk"', 'system-ui', 'sans-serif'],
      },
      colors: {
        ink: '#1a1f2b',
        muted: '#5f6b7c',
        paper: '#fafaf8',
        surface: '#ffffff',
        brand: {
          50: '#eef6f6',
          100: '#d6eaeb',
          200: '#b0d6d8',
          500: '#2f7d7f',
          600: '#246668',
          700: '#1d5254',
        },
        accent: '#e8b44c',
      },
      boxShadow: {
        soft: '0 8px 30px rgba(26, 31, 43, 0.06)',
        card: '0 2px 8px rgba(26, 31, 43, 0.06), 0 12px 28px rgba(26, 31, 43, 0.04)',
      }
    },
  },
  plugins: [],
}
