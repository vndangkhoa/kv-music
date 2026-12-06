/** @type {import('tailwindcss').Config} */
export default {
    content: [
        "./index.html",
        "./src/**/*.{js,ts,jsx,tsx}",
    ],
    theme: {
        extend: {
            screens: {
                'fold': '600px',
                'tablet': '900px',
                'desktop': '1200px',
            },
            fontFamily: {
                sans: [
                    '-apple-system',
                    'BlinkMacSystemFont',
                    '"SF Pro Text"',
                    '"SF Pro Display"',
                    '"Segoe UI"',
                    'system-ui',
                    'sans-serif',
                ],
                display: [
                    '-apple-system',
                    'BlinkMacSystemFont',
                    '"SF Pro Display"',
                    '"SF Pro Text"',
                    'system-ui',
                    'sans-serif',
                ],
                mono: [
                    'ui-monospace',
                    '"SF Mono"',
                    'SFMono-Regular',
                    'Menlo',
                    'Monaco',
                    'monospace',
                ],
            },
        },
    },
    plugins: [require('tailwindcss-animate')],
}
