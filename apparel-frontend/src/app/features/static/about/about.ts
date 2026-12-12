import { Component } from '@angular/core';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-about',
  imports: [],
  templateUrl: './about.html',
  styleUrl: './about.scss',
})
export class About {
  private whatsappUrl(message: string): string {
    const number = environment.whatsappNumber.replace(/\D/g, '');
    return `https://wa.me/${number}?text=${encodeURIComponent(message)}`;
  }

  get customOrderUrl(): string {
    return this.whatsappUrl('Hello Fab Inn Readymade! I would like to enquire about a custom order.');
  }

  get wholesaleOrderUrl(): string {
    return this.whatsappUrl('Hello Fab Inn Readymade! I would like to enquire about a wholesale order.');
  }
}
