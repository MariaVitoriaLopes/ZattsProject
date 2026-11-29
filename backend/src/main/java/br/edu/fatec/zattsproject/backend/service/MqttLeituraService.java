package br.edu.fatec.zattsproject.backend.service;

import br.edu.fatec.zattsproject.backend.dto.DashboardDTO;
import br.edu.fatec.zattsproject.backend.model.Consumo;
import br.edu.fatec.zattsproject.backend.model.ConsumoRealtime;
import br.edu.fatec.zattsproject.backend.model.Dispositivo;
import br.edu.fatec.zattsproject.backend.repository.ConsumoRealtimeRepository;
import br.edu.fatec.zattsproject.backend.repository.DispositivoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class MqttLeituraService {
    @Lazy
    private final ConsumoService consumoService;
    private final ConsumoRealtimeRepository realtimeRepository;
    private final DispositivoRepository dispositivoRepository;
    private final ObjectMapper objectMapper;
    private final SseService sseService;
    private final AlertaDisparoService alertaDisparoService;
    private final CalculadoraTarifaService calculadoraTarifaService;
    // Buffer da hora utiliza chave composta: "chaveIsolamento_horaISO"
    private final Map<String, AcumuladorHora> bufferAcumulado = new ConcurrentHashMap<>();
    private final Map<String, AcumuladorMinuto> bufferMinutoRealtime = new ConcurrentHashMap<>();
    private final Map<String, List<DashboardDTO.PontoGraficoMinuto>> bufferPontosGrafico = new ConcurrentHashMap<>();

    public void processarEMensurarLeitura(String payloadJson) {
        try {
            Consumo consumoInstantaneo = objectMapper.readValue(payloadJson, Consumo.class);

            if (consumoInstantaneo.getDataHora() == null) {
                consumoInstantaneo.setDataHora(LocalDateTime.now(ZoneId.of("America/Sao_Paulo")));
            }

            String usuarioId = resolverUsuarioEDispositivo(consumoInstantaneo);

            if (usuarioId == null) {
                log.warn("Leitura MQTT ignorada: usuário não identificado.");
                return;
            }

            consumoInstantaneo.setUsuarioId(usuarioId);
            String dispositivoId = consumoInstantaneo.getDispositivoId();
            String chaveIsolamento =
                    (dispositivoId != null && !dispositivoId.isBlank()) ? dispositivoId : usuarioId;

            String horaMinutoAtualStr = consumoInstantaneo
                                        .getDataHora()
                                        .format(DateTimeFormatter.ofPattern("HH:mm"));
            double valKwh = valorPositivoOuZero(consumoInstantaneo.getConsumoKwh());

            // 1. GRAVAÇÃO MINUTO A MINUTO (Salva em consumo_realtime na troca de minuto)
            LocalDateTime minutoAtualTruncado = consumoInstantaneo.getDataHora()
                                                                  .truncatedTo(ChronoUnit.MINUTES);

            bufferMinutoRealtime.compute(chaveIsolamento, (chave, acMinuto) ->
            {
                if (acMinuto != null && !acMinuto.minutoChave.equals(minutoAtualTruncado)) {
                    double consumoMinuto = Math.round(acMinuto.somaKwh * 100000.0) / 100000.0;
                    consumoService.salvarRealtimeMinuto(acMinuto.usuarioId,
                                                        acMinuto.dispositivoId,
                                                        consumoMinuto,
                                                        acMinuto.minutoChave);
                    acMinuto = null;
                }

                if (acMinuto == null) {
                    acMinuto = new AcumuladorMinuto(minutoAtualTruncado, usuarioId, dispositivoId);
                }

                acMinuto.somaKwh += valKwh;
                return acMinuto;
            });

            // 2. ATUALIZA GRÁFICO EM MEMÓRIA
            List<DashboardDTO.PontoGraficoMinuto> listaPontos = bufferPontosGrafico.computeIfAbsent(chaveIsolamento, k -> new CopyOnWriteArrayList<>());

            if (!listaPontos.isEmpty()) {
                DashboardDTO.PontoGraficoMinuto ultimoPonto = listaPontos.get(
                        listaPontos.size() - 1);
                if (ultimoPonto.getHora().equals(horaMinutoAtualStr)) {
                    double novoValor = ultimoPonto.getConsumoKwh() + valKwh;
                    ultimoPonto.setConsumoKwh(Math.round(novoValor * 100000.0) / 100000.0);
                } else {
                    adicionarNovoPonto(listaPontos, horaMinutoAtualStr, valKwh);
                }
            } else {
                adicionarNovoPonto(listaPontos, horaMinutoAtualStr, valKwh);
            }

            // 3. CÁLCULO E ENVIO DO VALOR ACUMULADO DA CONTA VIA SSE
            double totalKwhMes = (dispositivoId != null && !dispositivoId.isBlank()) ?
                    consumoService.obterConsumoAcumuladoMesAtualPorDispositivo(dispositivoId) +
                    obterConsumoAcumuladoHoraAtualPorDispositivo(dispositivoId) :
                    consumoService.obterConsumoAcumuladoMesAtual(usuarioId) +
                    obterConsumoAcumuladoHoraAtual(usuarioId);

            double estimativaContaReais = calculadoraTarifaService.calcularEstimativaOficialContaMensal(totalKwhMes, CalculadoraTarifaService.BandeiraTarifaria.VERDE);
            consumoInstantaneo.setValorEstimadoReais(
                    Math.round(estimativaContaReais * 100.0) / 100.0);

            sseService.sendConsumoToAll(consumoInstantaneo);

            double potenciaWatts = valorPositivoOuZero(consumoInstantaneo.getPotenciaWatts());
            double correnteAmperes = valorPositivoOuZero(consumoInstantaneo.getCorrenteAmperes());

            // 4. ACUMULADOR DA HORA EM MEMÓRIA
            LocalDateTime horaAtualTruncada = consumoInstantaneo.getDataHora()
                                                                .truncatedTo(ChronoUnit.HOURS);
            String chaveBufferHora = chaveIsolamento + "_" + horaAtualTruncada.toString();

            AcumuladorHora acumuladorAtual = bufferAcumulado.compute(chaveBufferHora, (chave, acumulador) -> {
                if (acumulador == null) {
                    acumulador = new AcumuladorHora(horaAtualTruncada, usuarioId, dispositivoId);
                }

                acumulador.somaKwh += valKwh;
                acumulador.somaPotenciaWatts += potenciaWatts;
                acumulador.somaCorrenteAmperes += correnteAmperes;
                acumulador.quantidadeLeituras++;

                return acumulador;
            });

            if (acumuladorAtual != null) {
                double potenciaMediaAtual = acumuladorAtual.quantidadeLeituras > 0 ?
                        (acumuladorAtual.somaPotenciaWatts / acumuladorAtual.quantidadeLeituras) :
                        0.0;

                try {
                    alertaDisparoService.avaliarEmTempoReal(usuarioId, acumuladorAtual.somaKwh, potenciaMediaAtual);
                } catch (Exception e) {
                    log.error("Erro nos alertas em tempo real:", e);
                }
            }

        } catch (Exception e) {
            log.error("Erro ao processar leitura do MQTT:", e);
        }
    }

    @Scheduled(cron = "0 0 * * * *", zone = "America/Sao_Paulo")
    public void consolidarEGravarHorasFechadas() {
        log.info(">>> FECHANDO E CONSOLIDANDO CONSUMO DA HORA NO ATLAS <<<");

        if (bufferAcumulado.isEmpty()) {
            return;
        }

        Map<String, AcumuladorHora> copiaParaProcessamento = new HashMap<>(bufferAcumulado);

        copiaParaProcessamento.forEach((chave, acumulador) -> {
            if (acumulador != null && acumulador.quantidadeLeituras > 0) {
                salvarConsumoFechadoNoAtlas(acumulador.usuarioId, acumulador);
                bufferAcumulado.remove(chave);
            }
        });
    }

    private void adicionarNovoPonto(List<DashboardDTO.PontoGraficoMinuto> listaPontos,
                                    String horaMinuto,
                                    double valKwh) {
        DashboardDTO.PontoGraficoMinuto novoPonto = new DashboardDTO.PontoGraficoMinuto();
        novoPonto.setHora(horaMinuto);
        novoPonto.setConsumoKwh(Math.round(valKwh * 100000.0) / 100000.0);
        listaPontos.add(novoPonto);

        if (listaPontos.size() > 10) {
            listaPontos.remove(0);
        }
    }

    private String resolverUsuarioEDispositivo(Consumo consumo) {
        if (consumo.getMacAddress() != null && !consumo.getMacAddress().isBlank()) {
            Optional<Dispositivo> dispositivo = dispositivoRepository.findByMacAddress(consumo.getMacAddress());
            if (dispositivo.isPresent() && dispositivo.get().isAtivo()) {
                consumo.setDispositivoId(dispositivo.get().getId());
                if (consumo.getUsuarioId() == null || consumo.getUsuarioId().isBlank()) {
                    consumo.setUsuarioId(dispositivo.get().getUsuarioId());
                }
                return dispositivo.get().getUsuarioId();
            }
        }

        if (consumo.getUsuarioId() != null && !consumo.getUsuarioId().isBlank()) {
            if (consumo.getDispositivoId() == null || consumo.getDispositivoId().isBlank()) {
                List<Dispositivo> lista = dispositivoRepository.findByUsuarioId(consumo.getUsuarioId());
                if (lista != null && !lista.isEmpty()) {
                    consumo.setDispositivoId(lista.get(0).getId());
                }
            }
            return consumo.getUsuarioId();
        }

        return null;
    }

    private void salvarConsumoFechadoNoAtlas(String usuarioId, AcumuladorHora acumulador) {
        double potenciaMedia = acumulador.quantidadeLeituras > 0 ?
                (acumulador.somaPotenciaWatts / acumulador.quantidadeLeituras) : 0.0;

        double correnteMedia = acumulador.quantidadeLeituras > 0 ?
                (acumulador.somaCorrenteAmperes / acumulador.quantidadeLeituras) : 0.0;

        Consumo consumoFechado = Consumo.builder().dispositivoId(acumulador.dispositivoId)
                                        .usuarioId(usuarioId).consumoKwh(
                        Math.round(acumulador.somaKwh * 100000.0) / 100000.0)
                                        .potenciaWatts(Math.round(potenciaMedia * 100.0) / 100.0)
                                        .correnteAmperes(Math.round(correnteMedia * 100.0) / 100.0)
                                        .voltagem(220.0).dataHora(acumulador.horaChave).build();

        Consumo salvo = consumoService.salvar(consumoFechado);

        log.info(">>> CONSUMO DA HORA CONSOLIDADO E SALVO NO ATLAS: ID={} | Total={} kWh", salvo.getId(), salvo.getConsumoKwh());
    }

    public double obterConsumoAcumuladoHoraAtual(String usuarioId) {
        if (usuarioId == null) {
            return 0.0;
        }

        return bufferAcumulado.values().stream().filter(ac -> usuarioId.equals(ac.usuarioId))
                              .mapToDouble(ac -> ac.somaKwh).sum();
    }

    public double obterConsumoAcumuladoHoraAtualPorDispositivo(String dispositivoId) {
        if (dispositivoId == null) {
            return 0.0;
        }

        return bufferAcumulado.values().stream()
                              .filter(ac -> dispositivoId.equals(ac.dispositivoId))
                              .mapToDouble(ac -> ac.somaKwh).sum();
    }

    public List<DashboardDTO.PontoGraficoMinuto> obterPontosGraficoTempoReal(String usuarioId) {
        if (usuarioId == null) {
            return new ArrayList<>();
        }

        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Sao_Paulo"));
        List<DashboardDTO.PontoGraficoMinuto> pontos = new ArrayList<>();

        for (int i = 9; i >= 0; i--) {
            LocalDateTime minutoAlvo = agora.minusMinutes(i);
            LocalDateTime inicioMinuto = minutoAlvo.withSecond(0).withNano(0);
            LocalDateTime fimMinuto = minutoAlvo.withSecond(59).withNano(999999999);
            String horaMinutoStr = minutoAlvo.format(DateTimeFormatter.ofPattern("HH:mm"));

            List<ConsumoRealtime> leiturasBanco = realtimeRepository.findByUsuarioIdAndDataHoraBetween(usuarioId, inicioMinuto, fimMinuto);
            double consumoMinuto = leiturasBanco.stream()
                                                .mapToDouble(c -> c.getConsumoKwh() != null ?
                                                        c.getConsumoKwh() : 0.0).sum();

            for (AcumuladorMinuto acMinuto : bufferMinutoRealtime.values()) {
                if (usuarioId.equals(acMinuto.usuarioId) &&
                    acMinuto.minutoChave.equals(minutoAlvo.truncatedTo(ChronoUnit.MINUTES))) {
                    consumoMinuto += acMinuto.somaKwh;
                }
            }

            DashboardDTO.PontoGraficoMinuto p = new DashboardDTO.PontoGraficoMinuto();
            p.setHora(horaMinutoStr);
            p.setConsumoKwh(Math.round(consumoMinuto * 100000.0) / 100000.0);
            pontos.add(p);
        }

        return pontos;
    }

    public List<DashboardDTO.PontoGraficoMinuto> obterPontosGraficoTempoRealPorDispositivo(
            String dispositivoId) {
        if (dispositivoId == null) {
            return new ArrayList<>();
        }

        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Sao_Paulo"));
        List<DashboardDTO.PontoGraficoMinuto> pontos = new ArrayList<>();

        for (int i = 9; i >= 0; i--) {
            LocalDateTime minutoAlvo = agora.minusMinutes(i);
            LocalDateTime inicioMinuto = minutoAlvo.withSecond(0).withNano(0);
            LocalDateTime fimMinuto = minutoAlvo.withSecond(59).withNano(999999999);
            String horaMinutoStr = minutoAlvo.format(DateTimeFormatter.ofPattern("HH:mm"));

            List<ConsumoRealtime> leiturasBanco = realtimeRepository.findByDispositivoIdAndDataHoraBetween(dispositivoId, inicioMinuto, fimMinuto);
            double consumoMinuto = leiturasBanco.stream()
                                                .mapToDouble(c -> c.getConsumoKwh() != null ?
                                                        c.getConsumoKwh() : 0.0).sum();

            AcumuladorMinuto acMinuto = bufferMinutoRealtime.get(dispositivoId);
            if (acMinuto != null &&
                acMinuto.minutoChave.equals(minutoAlvo.truncatedTo(ChronoUnit.MINUTES))) {
                consumoMinuto += acMinuto.somaKwh;
            }

            DashboardDTO.PontoGraficoMinuto p = new DashboardDTO.PontoGraficoMinuto();
            p.setHora(horaMinutoStr);
            p.setConsumoKwh(Math.round(consumoMinuto * 100000.0) / 100000.0);
            pontos.add(p);
        }

        return pontos;
    }

    private double valorPositivoOuZero(Double valor) {
        return (valor == null || !Double.isFinite(valor) || valor < 0) ? 0.0 : valor;
    }

    public static class AcumuladorHora {
        public LocalDateTime horaChave;
        public double somaKwh;
        public double somaPotenciaWatts;
        public double somaCorrenteAmperes;
        public int quantidadeLeituras;
        public String usuarioId;
        public String dispositivoId;

        AcumuladorHora(LocalDateTime horaChave, String usuarioId, String dispositivoId) {
            this.horaChave = horaChave;
            this.usuarioId = usuarioId;
            this.dispositivoId = dispositivoId;
            this.somaKwh = 0.0;
            this.somaPotenciaWatts = 0.0;
            this.somaCorrenteAmperes = 0.0;
            this.quantidadeLeituras = 0;
        }
    }

    public static class AcumuladorMinuto {
        public LocalDateTime minutoChave;
        public double somaKwh;
        public String usuarioId;
        public String dispositivoId;

        AcumuladorMinuto(LocalDateTime minutoChave, String usuarioId, String dispositivoId) {
            this.minutoChave = minutoChave;
            this.usuarioId = usuarioId;
            this.dispositivoId = dispositivoId;
            this.somaKwh = 0.0;
        }
    }
}