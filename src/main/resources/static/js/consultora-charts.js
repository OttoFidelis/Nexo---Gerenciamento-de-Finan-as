(function(){
    function toNumber(v) {
        if (typeof v === 'number') return v;
        if (typeof v === 'string') {
            return parseFloat(v.replace(/\./g, '').replace(',', '.')) || 0;
        }
        return 0;
    }

    function safeArrayFromDataAttr(str) {
        try {
            return JSON.parse(str);
        } catch (e) {
            if (!str) return [];
            // fallback: strip brackets and split
            return str.replace(/^\[|\]$/g, '').split(',').map(function(s){ return s.trim(); }).filter(Boolean);
        }
    }

    document.addEventListener('DOMContentLoaded', function() {
        // Read server-provided data from non-executable JSON block
        var dadosGrafico = { semanal: { labels: [], receitas: [], despesas: [] }, mensal: { labels: [], receitas: [], despesas: [] }, anual: { labels: [], receitas: [], despesas: [] } };
        var receitasMes = ['0','0','0','0','0','0','0','0','0','0','0','0'];
        var despesasMes = ['0','0','0','0','0','0','0','0','0','0','0','0'];
        var dataEl = document.getElementById('dados-grafico');
        if (dataEl) {
            try {
                var parsed = JSON.parse(dataEl.textContent || dataEl.innerText || '{}');
                if (parsed) {
                    dadosGrafico = parsed;
                    receitasMes = parsed.receitasMes || receitasMes;
                    despesasMes = parsed.despesasMes || despesasMes;
                }
            } catch (e) {
                console.error('Failed to parse dados-grafico JSON', e);
            }
        }

        // Initialize line chart if element present and Chart available
        var ctxEl = document.getElementById('graficoFinanceiro');
        if (ctxEl && typeof Chart !== 'undefined') {
            var ctx = ctxEl.getContext('2d');
            window.chartFinanceiro = new Chart(ctx, {
                type: 'line',
                data: {
                    labels: dadosGrafico.semanal.labels,
                    datasets: [{
                        label: 'Receitas',
                        data: dadosGrafico.semanal.receitas.map(toNumber),
                        backgroundColor: 'rgba(28, 200, 138, 0.1)',
                        borderColor: 'rgba(28, 200, 138, 1)',
                        borderWidth: 2,
                        fill: true,
                        pointRadius: 0,
                        pointHoverRadius: 4
                    }, {
                        label: 'Despesas',
                        data: dadosGrafico.semanal.despesas.map(toNumber),
                        backgroundColor: 'rgba(231, 74, 59, 0.1)',
                        borderColor: 'rgba(231, 74, 59, 1)',
                        borderWidth: 2,
                        fill: true,
                        pointRadius: 0,
                        pointHoverRadius: 4
                    }]
                },
                options: {
                    maintainAspectRatio: false,
                    legend: { display: true, position: 'bottom' },
                    scales: {
                        xAxes: [{ gridLines: { color: 'rgb(234, 236, 244)' }, ticks: { autoSkip: false } }],
                        yAxes: [{ gridLines: { color: 'rgb(234, 236, 244)' }, ticks: { beginAtZero: true, min: 0, callback: function(value){ return 'R$ ' + value.toLocaleString('pt-BR', {minimumFractionDigits:2}); } } }]
                    },
                    tooltips: { callbacks: { label: function(tooltipItem, data){ var label = data.datasets[tooltipItem.datasetIndex].label || ''; if(label) label += ': '; label += 'R$ ' + parseFloat(tooltipItem.yLabel).toLocaleString('pt-BR', {minimumFractionDigits:2}); return label; } } }
                }
            });

            window.alterarPeriodo = function(periodo) {
                document.querySelectorAll('.btn-periodo').forEach(function(btn){ btn.classList.remove('active'); });
                var btn = document.querySelector('[data-periodo="' + periodo + '"]'); if (btn) btn.classList.add('active');
                window.chartFinanceiro.data.labels = dadosGrafico[periodo].labels;
                window.chartFinanceiro.data.datasets[0].data = dadosGrafico[periodo].receitas.map(toNumber);
                window.chartFinanceiro.data.datasets[1].data = dadosGrafico[periodo].despesas.map(toNumber);
                window.chartFinanceiro.update();
            };

            document.querySelectorAll('.btn-periodo').forEach(function(btn) {
                btn.addEventListener('click', function() {
                    var periodo = btn.getAttribute('data-periodo') || 'semanal';
                    window.alterarPeriodo(periodo);
                });
            });
        }

        // Doughnut chart (uses receitasMes/despesasMes parsed above)
        var totalReceitas = receitasMes.map(toNumber).reduce(function(a,b){return a+b;},0);
        var totalDespesas = despesasMes.map(toNumber).reduce(function(a,b){return a+b;},0);
        var ctx2El = document.getElementById('graficoReceitasDespesas');
        if (ctx2El && typeof Chart !== 'undefined') {
            var ctx2 = ctx2El.getContext('2d');
            new Chart(ctx2, {
                type: 'doughnut',
                data: { labels: ['Receitas','Despesas'], datasets: [{ data: [totalReceitas, totalDespesas], backgroundColor: ['#1cc88a','#e74a3b'], borderColor: ['#ffffff'], borderWidth: 2 }] },
                options: { maintainAspectRatio: false, legend: { display: true, position: 'bottom' }, tooltips: { callbacks: { label: function(tooltipItem, data){ var label = data.labels[tooltipItem.index] || ''; var val = data.datasets[0].data[tooltipItem.index] || 0; return label + ': R$ ' + Number(val).toLocaleString('pt-BR', {minimumFractionDigits: 2}); } } } }
            });
        }

        // Set progress widths from data-width attributes
        document.querySelectorAll('[data-width]').forEach(function(el){
            var w = el.getAttribute('data-width');
            if (w) el.style.width = w + '%';
        });
    });
})();
