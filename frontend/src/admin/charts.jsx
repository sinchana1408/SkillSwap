import React, { useEffect, useRef } from 'react';
import { Chart, BarController, BarElement, LineController, LineElement, PointElement,
  CategoryScale, LinearScale, Tooltip } from 'chart.js';

Chart.register(BarController, BarElement, LineController, LineElement, PointElement,
  CategoryScale, LinearScale, Tooltip);

export function ChartCanvas({ title, data, trend = false }) {
  const canvas = useRef(null);
  useEffect(() => {
    if (!canvas.current || !data.length) return undefined;
    let chart;
    function draw() {
      chart?.destroy();
      const tokens = getComputedStyle(document.documentElement);
      const color = name => 'rgb(' + tokens.getPropertyValue('--' + name).trim() + ')';
      chart = new Chart(canvas.current, {
        type: trend ? 'line' : 'bar',
        data: { labels: data.map(p => p.label), datasets: [{ label: title, data: data.map(p => p.count),
          backgroundColor: color('primary'), borderColor: color('primary'), borderWidth: trend ? 2 : 0,
          borderRadius: trend ? 0 : 4, pointRadius: data.length > 30 ? 1 : 3, tension: 0 }] },
        options: { responsive: true, maintainAspectRatio: false, animation: false,
          indexAxis: trend ? 'x' : 'y',
          plugins: { tooltip: { enabled: true } },
          scales: {
            x: { beginAtZero: !trend, grid: { color: color('line') },
              ticks: { color: color('muted'), maxTicksLimit: 8, precision: 0 } },
            y: { beginAtZero: trend, grid: { color: color('line') },
              ticks: { color: color('muted'), precision: 0, autoSkip: false } },
          },
        },
      });
    }
    draw();
    const observer = new MutationObserver(draw);
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
    return () => { observer.disconnect(); chart?.destroy(); };
  }, [data, title, trend]);
  const height = trend ? 210 : Math.min(340, Math.max(160, data.length * 27 + 40));
  return <div className="mt-4" style={{position:'relative', height}}>
    <canvas ref={canvas} role="img" aria-label={title + ' chart'}/>
  </div>;
}
