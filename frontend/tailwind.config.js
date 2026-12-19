const color = name => 'rgb(var(--' + name + ') / <alpha-value>)';
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        canvas: color('canvas'), surface: color('surface'), raised: color('raised'),
        ink: color('ink'), muted: color('muted'), line: color('line'),
        primary: color('primary'), 'primary-hover': color('primary-hover'),
        link: color('link'), tint: color('tint'), tealbrand: color('tealbrand'),
        danger: color('danger'), success: color('success'), warning: color('warning'),
        // Existing feature views use these utilities. Bind them to the shared theme.
        slate: { 100: color('ink'), 200: color('ink'), 300: color('secondary'),
          400: color('muted'), 500: color('muted'), 600: color('line'),
          700: color('line'), 800: color('raised'), 900: color('surface'), 950: color('canvas') },
        teal: { 200: color('link'), 300: color('link'), 400: color('primary'),
          700: color('link'), 800: color('tint'), 900: color('tint'), 950: color('tint') },
        red: { 200: color('danger'), 300: color('danger'), 950: color('danger-bg') },
        amber: { 200: color('warning'), 300: color('warning'), 900: color('warning-bg') },
        blue: { 200: color('link'), 900: color('tint') },
      },
      fontFamily: { sans: ['Inter', 'Segoe UI', 'system-ui', 'sans-serif'] },
      boxShadow: { card: '0 2px 8px rgb(15 23 42 / .06)', float: '0 12px 32px rgb(15 23 42 / .16)' },
      borderRadius: { card: '1rem' },
      transitionDuration: { ui: '160ms' },
    },
  },
  plugins: [],
};
