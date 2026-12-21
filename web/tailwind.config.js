/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Plus Jakarta Sans Variable"', 'system-ui', 'sans-serif'],
      },
      colors: {
        // Azul-petróleo da lagoa: cor institucional.
        lagoa: {
          50: '#effaf9', 100: '#d6f1ef', 200: '#afe2df', 300: '#7bcbc8', 400: '#4aacab',
          500: '#2e8f90', 600: '#237276', 700: '#1f5c60', 800: '#1d4b4f', 900: '#0b3a3e', 950: '#062427',
        },
        // Neutros quentes (areia), menos frios que o cinza padrão.
        areia: {
          50: '#f7f5f0', 100: '#efebe2', 200: '#e0d9ca', 300: '#c9bfab', 400: '#a89c84',
          500: '#8a7e67', 600: '#6e6452', 700: '#564e41', 800: '#3a352d', 900: '#25221d', 950: '#161411',
        },
        // Pôr do sol: destaque e alertas.
        sol: { 50: '#fff6ed', 100: '#ffe9d4', 400: '#fb8a3c', 500: '#f26a1b', 600: '#d95311' },
      },
      boxShadow: {
        cartao: '0 1px 2px rgb(22 20 17 / 0.06), 0 4px 16px -6px rgb(22 20 17 / 0.10)',
        flutuante: '0 12px 40px -12px rgb(11 58 62 / 0.35)',
      },
      keyframes: {
        entrar: { from: { opacity: '0', transform: 'translateY(6px)' }, to: { opacity: '1', transform: 'none' } },
        brilho: { '0%': { boxShadow: '0 0 0 0 rgb(46 143 144 / 0.55)' }, '100%': { boxShadow: '0 0 0 10px rgb(46 143 144 / 0)' } },
        onda: { '0%': { transform: 'translateX(0)' }, '100%': { transform: 'translateX(-50%)' } },
      },
      animation: {
        entrar: 'entrar .35s ease-out both',
        brilho: 'brilho 1.2s ease-out 2',
        onda: 'onda 18s linear infinite',
      },
    },
  },
  plugins: [],
}
