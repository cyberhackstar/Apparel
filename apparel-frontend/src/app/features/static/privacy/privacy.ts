import { Component } from '@angular/core';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-privacy',
  imports: [],
  templateUrl: './privacy.html',
  styleUrl: './privacy.scss',
})
export class Privacy {
  readonly whatsappUrl =
    `https://wa.me/${environment.whatsappNumber}?text=${encodeURIComponent('Hello Fab Inn Readymade, I have a privacy-related question.')}`;
}
