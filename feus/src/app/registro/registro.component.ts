import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';
import { environment } from '../../environments/environment';

// Stripe.js se carga con el <script> de index.html
declare const Stripe: any;

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [FormsModule, RouterLink],
  templateUrl: './registro.component.html'
})
export class RegistroComponent implements AfterViewInit {

  private usuarioService = inject(UsuarioService);
  private cdr = inject(ChangeDetectorRef);

  @ViewChild('lienzo') lienzo!: ElementRef<HTMLCanvasElement>;

  nombre = '';
  apellidos = '';
  correo = '';
  password = '';
  confirmacionPassword = '';

  mensaje = '';
  error = '';
  enCurso = false;
  terminado = false;
  haFirmado = false;

  private stripe: any;
  private card: any;
  private dibujando = false;

  ngAfterViewInit() {
    if (typeof Stripe === 'undefined') {
      this.error = 'No se ha podido cargar el sistema de pagos';
      return;
    }
    this.stripe = Stripe(environment.stripePublicKey);
    const elements = this.stripe.elements();
    this.card = elements.create('card', { hidePostalCode: true });
    this.card.mount('#card-element');
  }

  // ---------- Firma en el canvas ----------

  empezar(e: PointerEvent) {
    const canvas = this.lienzo.nativeElement;
    const ctx = canvas.getContext('2d')!;
    const p = this.punto(e);
    this.dibujando = true;
    ctx.beginPath();
    ctx.moveTo(p.x, p.y);
    canvas.setPointerCapture(e.pointerId);
  }

  dibujar(e: PointerEvent) {
    if (!this.dibujando) return;
    const ctx = this.lienzo.nativeElement.getContext('2d')!;
    const p = this.punto(e);
    ctx.lineWidth = 2;
    ctx.lineCap = 'round';
    ctx.strokeStyle = '#000000';
    ctx.lineTo(p.x, p.y);
    ctx.stroke();
    this.haFirmado = true;
  }

  terminar() {
    this.dibujando = false;
  }

  borrar() {
    const canvas = this.lienzo.nativeElement;
    canvas.getContext('2d')!.clearRect(0, 0, canvas.width, canvas.height);
    this.haFirmado = false;
  }

  private punto(e: PointerEvent) {
    const canvas = this.lienzo.nativeElement;
    const rect = canvas.getBoundingClientRect();
    const escala = canvas.width / rect.width;
    return { x: (e.clientX - rect.left) * escala, y: (e.clientY - rect.top) * escala };
  }

  // ---------- Registro + pago ----------

  registrar() {
    this.error = '';
    this.mensaje = '';

    if (!this.haFirmado) {
      this.error = 'Tienes que firmar en el recuadro';
      return;
    }

    this.enCurso = true;
    this.usuarioService.registrarCiudadano({
      nombre: this.nombre,
      apellidos: this.apellidos,
      correo: this.correo,
      password: this.password,
      confirmacionPassword: this.confirmacionPassword,
      firma: this.lienzo.nativeElement.toDataURL('image/png')
    }).subscribe({
      next: respuesta => this.pagar(respuesta.clientSecret),
      error: e => this.fallo(e)
    });
  }

  private async pagar(clientSecret: string) {
    const resultado = await this.stripe.confirmCardPayment(clientSecret, {
      payment_method: { card: this.card }
    });

    if (resultado.error) {
      this.error = resultado.error.message;
      this.enCurso = false;
      this.cdr.detectChanges();
      return;
    }

    this.usuarioService.confirmarPagoRegistro({ correo: this.correo, clientSecret }).subscribe({
      next: () => {
        this.terminado = true;
        this.enCurso = false;
        this.mensaje = 'Cuenta creada y pago de 100 € realizado. Revisa tu correo para confirmar la cuenta.';
      },
      error: e => this.fallo(e)
    });
  }

  private fallo(e: any) {
    this.error = e?.error?.message ?? 'No se pudo completar el registro';
    this.enCurso = false;
    this.cdr.detectChanges();
  }
}