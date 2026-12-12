import { Component } from '@angular/core';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-contact',
  imports: [],
  templateUrl: './contact.html',
  styleUrl: './contact.scss',
})
export class Contact {
  readonly whatsappUrl =
    `https://wa.me/${environment.whatsappNumber}?text=${encodeURIComponent('Hello Fab Inn Readymade! I would like to get in touch.')}`;
}
