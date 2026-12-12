/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ["./src/**/*.{html,ts}"],
  theme: {
    extend: {
      colors: {
        ivory: '#FFFCFA',
        wine: { DEFAULT: '#D94F98', dark: '#BE3D83', light: '#F7D4E7' },
        blush: '#FFF0F7',
        ink: '#473A44',
        gold: '#E9D6AD',
        sky: '#EEF8FB',
        lavender: '#F7F1FA',
      },
      fontFamily: {
        display: ['"Fraunces"', 'serif'],
        body: ['"Manrope"', 'sans-serif'],
      },
      borderRadius: {
        petal: '28px 8px 28px 8px',
        'petal-sm': '14px 4px 14px 4px',
      },
      boxShadow: {
        card: '0 2px 20px -4px rgba(71, 58, 68, 0.10)',
        cardHover: '0 12px 32px -8px rgba(217, 79, 152, 0.18)',
      },
    },
  },
  plugins: [],
}
