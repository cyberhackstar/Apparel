import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [RouterLink],
  template: `
    <footer class="bg-gradient-to-br from-blush/70 via-ivory to-sky/80 text-ink mt-24 border-t border-ink/10">
      <div class="max-w-7xl mx-auto px-6 py-14 grid grid-cols-2 md:grid-cols-4 gap-10">
        <div class="col-span-2 space-y-3">
          <img src="/fab-inn-readymade.svg" alt="Fab Inn Readymade — Better for Tomorrow"
               class="w-36 h-28 object-contain object-left" loading="lazy" />
          <p class="font-display text-xl text-ink">Better for Tomorrow</p>
          <p class="font-body text-sm text-ink/65 max-w-xs leading-relaxed">
            Ready-made styles for every day. Find a look that feels like you.
          </p>
        </div>
        <div>
          <p class="eyebrow text-wine mb-3 text-xs tracking-wider uppercase font-semibold">Shop</p>
          <ul class="space-y-2 font-body text-sm text-ink/75">
            <li><a routerLink="/products" class="hover:text-wine transition-colors">All Products</a></li>
            <li><a routerLink="/wishlist" class="hover:text-wine transition-colors">Wishlist</a></li>
            <li><a routerLink="/orders" class="hover:text-wine transition-colors">Track Order</a></li>
            <li><a routerLink="/about-us" class="hover:text-wine transition-colors">About Us</a></li>
          </ul>
        </div>
        <div>
          <p class="eyebrow text-wine mb-3 text-xs tracking-wider uppercase font-semibold">Support</p>
          <ul class="space-y-2 font-body text-sm text-ink/75">
            <li><a routerLink="/contact-us" class="hover:text-wine transition-colors">Contact Us</a></li>
            <li><a routerLink="/shipping-and-returns" class="hover:text-wine transition-colors">Returns &amp; Exchanges</a></li>
            <li><a routerLink="/shipping-and-returns" class="hover:text-wine transition-colors">Shipping Info</a></li>
            <li><a routerLink="/privacy-policy" class="hover:text-wine transition-colors">Privacy Policy</a></li>
            <li><a routerLink="/terms-and-conditions" class="hover:text-wine transition-colors">Terms &amp; Conditions</a></li>
            <li><a [href]="whatsappUrl" target="_blank" rel="noopener noreferrer" class="hover:text-wine transition-colors">WhatsApp Us</a></li>
          </ul>
        </div>
      </div>
      <div class="border-t border-ink/10 py-6 text-center font-body text-xs text-ink/55">
        &copy; 2026 Fab Inn Readymade. All rights reserved.
      </div>
    </footer>
  `,
})
export class FooterComponent {
  readonly whatsappUrl =
    `https://wa.me/${environment.whatsappNumber}?text=${encodeURIComponent('Hello Fab Inn Readymade! I have a question about your collection.')}`;
}