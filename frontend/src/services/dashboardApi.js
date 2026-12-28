import api from './api';

/** API-14: Số đếm badge trên Header và giờ server. */
export function getHeaderBadges() {
  return api.get('/header/badges');
}
