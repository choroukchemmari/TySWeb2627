package edu.uclm.esi.tysweb.bealquileres.http;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import edu.uclm.esi.tysweb.bealquileres.dto.SesionDto;
import edu.uclm.esi.tysweb.bealquileres.services.SimuladorClient;
import jakarta.annotation.PreDestroy;

/**
 * Consultar mapa: mientras la conexión está abierta, envía cada pocos segundos
 * las bicicletas que el simulador tiene en el municipio del funcionario.
 * El municipio sale de la sesión certificada por beusu (la guarda el
 * interceptor del handshake), nunca de lo que diga el cliente.
 */
@Component
public class MapaWebSocketHandler extends TextWebSocketHandler {

    private static final long PERIODO_MS = 2000;

    @Autowired
    private SimuladorClient simuladorClient;

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final Map<String, ScheduledFuture<?>> tareas = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        SesionDto sesion = (SesionDto) session.getAttributes().get("sesion");
        ScheduledFuture<?> tarea = this.scheduler.scheduleWithFixedDelay(
                () -> enviar(session, sesion.municipio()), 0, PERIODO_MS, TimeUnit.MILLISECONDS);
        this.tareas.put(session.getId(), tarea);
    }

    private void enviar(WebSocketSession session, String municipio) {
        try {
            if (!session.isOpen())
                return;

            String mensaje;
            try {
                mensaje = this.simuladorClient.getVehiculosJson(municipio);
            } catch (Exception e) {
                mensaje = "{\"error\":\"El simulador no está disponible o no conoce su municipio\"}";
            }

            synchronized (session) {
                session.sendMessage(new TextMessage(mensaje));
            }
        } catch (IOException e) {
            cancelar(session.getId());
        } catch (Exception e) {
            // Que un fallo puntual no detenga las siguientes ejecuciones
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cancelar(session.getId());
    }

    private void cancelar(String sessionId) {
        ScheduledFuture<?> tarea = this.tareas.remove(sessionId);
        if (tarea != null)
            tarea.cancel(false);
    }

    @PreDestroy
    public void cerrar() {
        this.scheduler.shutdownNow();
    }
}