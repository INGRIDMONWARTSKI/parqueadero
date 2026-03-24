package com.example.demoparck.services;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortDataListener;
import com.fazecast.jSerialComm.SerialPortEvent;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class ArduinoService {

    private SerialPort puerto;
    private String buffer = "";

    public void conectar(String nombrePuerto, Consumer<String> listener) {

        puerto = SerialPort.getCommPort(nombrePuerto);
        puerto.setBaudRate(9600);
        puerto.setComPortTimeouts(SerialPort.TIMEOUT_SCANNER, 0, 0);

        if (!puerto.openPort()) {
            System.out.println("❌ Error abriendo el puerto " + nombrePuerto);
            return;
        }

        System.out.println("✔ Puerto conectado: " + nombrePuerto);

        puerto.addDataListener(new SerialPortDataListener() {

            @Override
            public int getListeningEvents() {
                return SerialPort.LISTENING_EVENT_DATA_AVAILABLE;
            }

            @Override
            public void serialEvent(SerialPortEvent event) {
                if (event.getEventType() != SerialPort.LISTENING_EVENT_DATA_AVAILABLE) return;

                byte[] data = new byte[puerto.bytesAvailable()];
                puerto.readBytes(data, data.length);

                String recibido = new String(data, StandardCharsets.UTF_8);
                buffer += recibido;

                if (buffer.contains("\n")) {
                    String linea = buffer.trim();
                    buffer = "";

                    System.out.println("📩 Arduino dice: " + linea);
                    listener.accept(linea);
                }
            }
        });
    }

    public void desconectar() {
        if (puerto != null && puerto.isOpen()) {
            puerto.closePort();
            System.out.println("🔌 Puerto COM cerrado");
        }
    }
}
