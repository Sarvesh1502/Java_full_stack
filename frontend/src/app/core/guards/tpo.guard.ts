import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '../services/auth.service';

export const tpoGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.isTpo()) {
    return true;
  }

  // Logged-in students are sent home; anonymous users are asked to log in.
  return router.createUrlTree([auth.isLoggedIn() ? '/' : '/login']);
};
